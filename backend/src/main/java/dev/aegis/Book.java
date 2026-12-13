package dev.aegis;

import static dev.aegis.Lifecycle.*;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

import jakarta.validation.constraints.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class Book {
  final JdbcTemplate db;
  final Events events;

  Book(JdbcTemplate db, Events events) {
    this.db = db;
    this.events = events;
  }

  record Payment(
      @NotBlank @Size(max = 40) String src,
      @NotBlank @Size(max = 40) String dst,
      @NotNull @Positive @Digits(integer = 15, fraction = 2) BigDecimal amount,
      @NotNull @Pattern(regexp = "[A-Z]{2}") String country) {}

  record Account(
      String id, String currency, BigDecimal available, BigDecimal ceiling, boolean active) {}

  static ResponseStatusException conflict(String reason) {
    return new ResponseStatusException(CONFLICT, reason);
  }

  Map<String, Account> lock(String org, String src, String dst) {
    var pair = new HashMap<String, Account>();
    db.query(
        """
        select id,currency,balance-reserved,ceiling,active from accounts
        where tenant=? and id in (?,?) order by id for update
        """,
        r -> {
          pair.put(
              r.getString(1),
              new Account(
                  r.getString(1),
                  r.getString(2),
                  r.getBigDecimal(3),
                  r.getBigDecimal(4),
                  r.getBoolean(5)));
        },
        org,
        src,
        dst);
    if (pair.size() != 2) throw new ResponseStatusException(NOT_FOUND, "Account pair unavailable");
    if (!pair.get(src).currency.equals(pair.get(dst).currency)) throw conflict("Currency mismatch");
    return pair;
  }

  Map<String, Object> find(String org, String id) {
    return db.queryForList("select * from transfers where tenant=? and id=?", org, id).stream()
        .findFirst()
        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
  }

  @Transactional
  public Map<String, Object> create(Actor actor, String key, Payment p) {
    actor.require("ADMINISTRATOR", "OPERATOR");
    var org = actor.tenant();
    if (key == null
        || !key.matches("[a-zA-Z0-9_-]{1,96}")
        || p.src.equals(p.dst)
        || p.amount.signum() <= 0) throw new ResponseStatusException(BAD_REQUEST);
    var amount = p.amount.setScale(2, RoundingMode.UNNECESSARY);
    db.queryForList("select pg_advisory_xact_lock(42,hashtext(?))", org + actor.login() + key);
    var old =
        db.queryForList(
            "select * from transfers where tenant=? and actor=? and request_key=?",
            org,
            actor.login(),
            key);
    if (!old.isEmpty()) {
      var t = old.getFirst();
      if (!amount.equals(t.get("amount"))
          || !p.src.equals(t.get("src"))
          || !p.dst.equals(t.get("dst"))
          || !p.country.equals(t.get("country")))
        throw conflict("Key already used for a different request");
      return t;
    }
    var pair = lock(org, p.src, p.dst);
    var a = pair.get(p.src);
    var risk = score(actor, p, a);
    String id = "TX-" + UUID.randomUUID();
    String rejection =
        !a.active || !pair.get(p.dst).active
            ? "Frozen account"
            : a.available.compareTo(amount) < 0
                ? "Insufficient funds"
                : amount.compareTo(a.ceiling) > 0
                    ? "Limit exceeded"
                    : risk.score() >= 90 ? "Risk threshold" : null;
    db.update(
        """
        insert into transfers(tenant,id,actor,request_key,src,dst,amount,currency,country,score,reasons,state)
        values(?,?,?,?,?,?,?,?,?,?,?,'CREATED')
        """,
        org,
        id,
        actor.login(),
        key,
        p.src,
        p.dst,
        amount,
        a.currency,
        p.country,
        risk.score(),
        risk.reasons());
    events.emit(actor, id, "CREATED", p.src + " → " + p.dst + " " + amount + " " + a.currency);
    step(actor, id, CREATED, VALIDATING, "");
    events.emit(actor, id, "RiskScoreCalculated", risk.score() + " " + risk.reasons());
    if (rejection != null) step(actor, id, VALIDATING, REJECTED, rejection);
    else {
      step(actor, id, VALIDATING, PENDING, "");
      reserve(org, p.src, amount);
      if (risk.score() >= 60) {
        step(actor, id, PENDING, UNDER_REVIEW, risk.reasons());
        db.update(
            "insert into incidents(tenant,id,priority) values(?,?,?)",
            org,
            id,
            risk.score() >= 75 ? "HIGH" : "MEDIUM");
        events.emit(actor, id, "IncidentCreated", risk.reasons());
      } else settle(actor, id, PENDING, p.src, p.dst, amount, a.currency);
    }
    return find(org, id);
  }

  Risk.Result score(Actor actor, Payment p, Account a) {
    var facts =
        db.queryForObject(
            """
            select avg(amount) filter(where state='COMPLETED'),count(*) filter(where created>now()-interval '1 minute'),
            coalesce(bool_or(dst=? and amount=? and created>now()-interval '10 minutes'),false),
            coalesce((array_agg(country order by created desc))[1]<>?,false),count(*) filter(where actor=?)=0
            from (select * from transfers where tenant=? and src=? order by created desc limit 100) h
            """,
            (r, n) ->
                new Risk.Facts(
                    p.amount,
                    a.ceiling,
                    r.getBigDecimal(1),
                    r.getInt(2),
                    r.getBoolean(3),
                    r.getBoolean(4),
                    r.getBoolean(5),
                    LocalTime.now(ZoneOffset.UTC).getHour()),
            p.dst,
            p.amount,
            p.country,
            actor.login(),
            actor.tenant(),
            p.src);
    var weights = new HashMap<String, Integer>();
    db.query(
        "select name,weight from rules where tenant=?",
        r -> {
          weights.put(r.getString(1), r.getInt(2));
        },
        actor.tenant());
    return Risk.assess(facts, Risk.defaults(), weights);
  }

  void step(Actor a, String id, Lifecycle from, Lifecycle to, String detail) {
    if (db.update(
            "update transfers set state=? where tenant=? and id=? and state=?",
            from.next(to).name(),
            a.tenant(),
            id,
            from.name())
        != 1) throw conflict("Stale state");
    events.emit(a, id, to.name(), detail);
  }

  void reserve(String org, String src, BigDecimal value) {
    db.update(
        "update accounts set reserved=reserved+?,version=version+1 where tenant=? and id=?",
        value,
        org,
        src);
  }

  void settle(
      Actor actor,
      String id,
      Lifecycle from,
      String src,
      String dst,
      BigDecimal amount,
      String currency) {
    step(actor, id, from, PROCESSING, "");
    reserve(actor.tenant(), src, amount.negate());
    post(actor, id, false, src, dst, amount, currency);
    step(actor, id, PROCESSING, COMPLETED, "");
  }

  void post(
      Actor actor,
      String id,
      boolean reverse,
      String src,
      String dst,
      BigDecimal amount,
      String currency) {
    db.update(
        "insert into journal(tenant,id,reversal,debit,credit,amount,currency)"
            + " values(?,?,?,?,?,?,?)",
        actor.tenant(),
        id,
        reverse,
        src,
        dst,
        amount,
        currency);
    events.emit(actor, id, "AccountBalanceChanged", src + " → " + dst + " " + amount);
  }

  @Transactional
  public Map<String, Object> decide(Actor actor, String id, String action, String note) {
    actor.require("ADMINISTRATOR", "RISK_MANAGER", "COMPLIANCE_OFFICER");
    var org = actor.tenant();
    db.queryForList("select id from transfers where tenant=? and id=? for update", org, id);
    var t = find(org, id);
    var src = (String) t.get("src");
    var dst = (String) t.get("dst");
    var amount = (BigDecimal) t.get("amount");
    var currency = (String) t.get("currency");
    var pair = lock(org, src, dst);
    if (action.equals("reverse")) {
      if (pair.get(dst).available.compareTo(amount) < 0)
        throw conflict("Insufficient funds for reversal");
      step(actor, id, COMPLETED, REVERSED, note);
      post(actor, id, true, dst, src, amount, currency);
    } else {
      if (!"UNDER_REVIEW".equals(t.get("state"))) throw conflict("Not under review");
      switch (action) {
        case "approve" -> {
          if (!pair.get(src).active || !pair.get(dst).active) throw conflict("Frozen account");
          step(actor, id, UNDER_REVIEW, APPROVED, note);
          settle(actor, id, APPROVED, src, dst, amount, currency);
        }
        case "reject" -> {
          step(actor, id, UNDER_REVIEW, REJECTED, note);
          reserve(org, src, amount.negate());
        }
        case "claim", "comment" -> {
          db.update(
              "update incidents set stage='INVESTIGATING',owner=coalesce(?,owner) where tenant=?"
                  + " and id=?",
              action.equals("claim") ? actor.login() : null,
              org,
              id);
          events.emit(actor, id, action, note);
          return t;
        }
        default -> throw new ResponseStatusException(BAD_REQUEST);
      }
      db.update(
          "update incidents set stage='CLOSED',owner=? where tenant=? and id=?",
          actor.login(),
          org,
          id);
    }
    return find(org, id);
  }
}
