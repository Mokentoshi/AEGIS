package dev.aegis;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
@Profile("!worker")
class ConsoleApi {
  final Identity identity;
  final Book book;
  final JdbcTemplate db;
  final Events events;
  final MeterRegistry meters;

  ConsoleApi(Identity identity, Book book, JdbcTemplate db, Events events, MeterRegistry meters) {
    this.identity = identity;
    this.book = book;
    this.db = db;
    this.events = events;
    this.meters = meters;
  }

  Actor user(Principal principal) {
    return identity.actor(principal);
  }

  @GetMapping("/me")
  Object me(Principal p) {
    var a = user(p);
    return db.queryForMap(
        "select login,role,name,notify from members join tenants on tenant=id where login=?",
        a.login());
  }

  @GetMapping("/overview")
  Object overview(
      Principal p,
      @RequestParam(defaultValue = "30") int days,
      @RequestParam(defaultValue = "USD") String currency) {
    var org = user(p).tenant();
    if (!Set.of(1, 7, 30, 90).contains(days))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    String period =
        " from transfers where tenant=? and currency=? and created>=now()-? * interval '1 day' ";
    Object[] args = {org, currency, days};
    return Map.of(
        "summary",
            db.queryForMap(
                """
                select count(*) total,coalesce(sum(amount) filter(where state='COMPLETED'),0) volume,
                count(*) filter(where state='REJECTED') rejected,coalesce(round(avg(score),1),0) risk,
                count(*) filter(where state='UNDER_REVIEW') pending
                """
                    + period,
                args),
        "previous",
            db.queryForMap(
                """
                select count(*) total,coalesce(sum(amount) filter(where state='COMPLETED'),0) volume,
                count(*) filter(where state='REJECTED') rejected,coalesce(round(avg(score),1),0) risk
                from transfers where tenant=? and currency=? and created>=now()-? * interval '1 day'
                and created<now()-? * interval '1 day'
                """,
                org,
                currency,
                days * 2,
                days),
        "active",
            db.queryForObject(
                "select count(*) from accounts where tenant=? and active and currency=?",
                Long.class,
                org,
                currency),
        "series",
            db.queryForList(
                "select date_trunc('"
                    + (days == 1 ? "hour" : "day")
                    + "',created) bucket,count(*) total,coalesce(sum(amount) filter(where"
                    + " state='COMPLETED'),0) volume,round(avg(score),1) risk,count(*) filter(where"
                    + " state='REJECTED') rejected"
                    + period
                    + "group by 1 order by 1",
                args),
        "geo",
            db.queryForList(
                "select country,count(*) total" + period + "group by 1 order by 2 desc", args),
        "heat",
            db.queryForList(
                "select extract(isodow from created) dow,extract(hour from created)"
                    + " hr,round(avg(score)) score"
                    + period
                    + "group by 1,2",
                args),
        "distribution",
            db.queryForList(
                "select least(score/10,9)*10 band,count(*) total"
                    + period
                    + "group by 1 order by 1",
                args));
  }

  @GetMapping("/transactions")
  Object transactions(
      Principal p,
      @RequestParam(defaultValue = "") String q,
      @RequestParam(defaultValue = "") String state,
      @RequestParam(defaultValue = "created") String sort,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "") String account,
      @RequestParam(defaultValue = "") String currency,
      @RequestParam(defaultValue = "3650") int days) {
    String order =
        switch (sort) {
          case "amount" -> "transfers.amount";
          case "risk" -> "score";
          case "oldest" -> "created asc,id";
          default -> "created";
        };
    if (size < 1
        || size > 1000
        || page < 0
        || page > 1000000
        || q.length() > 128
        || days < 1
        || days > 3650) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    return db.queryForList(
        """
        select id,src,dst,amount::text amount,currency,country,score,state,created,reasons,count(*) over() matches
        from transfers where tenant=? and (?='' or state=?) and (?='' or src=? or dst=?) and (?='' or currency=?)
        and created>=now()-? * interval '1 day' and concat_ws(' ',id,src,dst,country,actor) ilike ?
        order by
        """
            + order
            + " desc,id limit ? offset ?",
        user(p).tenant(),
        state,
        state,
        account,
        account,
        account,
        currency,
        currency,
        days,
        "%" + q + "%",
        size,
        page * size);
  }

  @GetMapping("/transactions/{id}")
  Object detail(Principal p, @PathVariable String id) {
    var org = user(p).tenant();
    return Map.of(
        "payment",
        book.find(org, id),
        "journal",
        db.queryForList("select * from journal where tenant=? and id=? order by posted", org, id),
        "events",
        db.queryForList(
            "select seq,actor,kind,detail,at from audit where tenant=? and aggregate_id=? order by"
                + " seq",
            org,
            id));
  }

  @PostMapping("/transactions")
  Object pay(
      Principal p,
      @RequestHeader("Idempotency-Key") String key,
      @Valid @RequestBody Book.Payment payment) {
    return book.create(user(p), key, payment);
  }

  record Note(@NotNull @Size(max = 400) String note) {}

  @PostMapping("/transactions/{id}/{action}")
  Object decide(
      Principal p,
      @PathVariable String id,
      @PathVariable String action,
      @Valid @RequestBody Note note) {
    return book.decide(user(p), id, action, note.note);
  }

  @GetMapping("/incidents")
  Object incidents(Principal p) {
    return db.queryForList(
        """
        select id,stage,owner,priority,score,amount,currency,src,dst,created,reasons from incidents join transfers using(tenant,id)
        where tenant=? order by stage='CLOSED',created desc limit 200
        """,
        user(p).tenant());
  }

  @GetMapping("/accounts")
  Object accounts(Principal p, @RequestParam(defaultValue = "") String q) {
    return db.queryForList(
        "select id,label,currency,balance,reserved,balance-reserved"
            + " available,ceiling,active,version from accounts where tenant=? and concat(id,label)"
            + " ilike ? order by id limit 250",
        user(p).tenant(),
        "%" + q + "%");
  }

  record NewAccount(
      @NotBlank @Size(max = 60) String label,
      @NotNull @Pattern(regexp = "USD|EUR|GBP") String currency) {}

  @PostMapping("/accounts")
  @Transactional
  public Object open(Principal p, @Valid @RequestBody NewAccount input) {
    var a = user(p);
    a.require("ADMINISTRATOR", "OPERATOR");
    var id = "AC-" + UUID.randomUUID().toString().substring(0, 8);
    db.update(
        "insert into accounts(tenant,id,label,currency,opening,balance) values(?,?,?,?,0,0)",
        a.tenant(),
        id,
        input.label,
        input.currency);
    events.emit(a, id, "AccountOpened", input.label);
    return Map.of("id", id);
  }

  record Limits(
      boolean active,
      @NotNull @Positive @Digits(integer = 15, fraction = 2) BigDecimal ceiling,
      long version) {}

  @PostMapping("/accounts/{id}")
  @Transactional
  public void update(Principal p, @PathVariable String id, @Valid @RequestBody Limits input) {
    var a = user(p);
    a.require("ADMINISTRATOR", "OPERATOR");
    if (db.update(
            "update accounts set active=?,ceiling=?,version=version+1 where tenant=? and id=? and"
                + " version=?",
            input.active,
            input.ceiling,
            a.tenant(),
            id,
            input.version)
        != 1) throw Book.conflict("Reload account");
    events.emit(a, id, "AccountUpdated", input.toString());
  }

  @GetMapping("/rules")
  Object rules(Principal p) {
    return db.queryForList(
        "select name,weight from rules where tenant=? order by name", user(p).tenant());
  }

  record Weight(@NotBlank String name, @Min(0) @Max(100) int weight) {}

  @PostMapping("/rules")
  @Transactional
  public void weight(Principal p, @Valid @RequestBody Weight w) {
    var a = user(p);
    a.require("ADMINISTRATOR", "RISK_MANAGER");
    if (db.update(
            "update rules set weight=? where tenant=? and name=?", w.weight, a.tenant(), w.name)
        != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    events.emit(a, w.name, "RuleChanged", w.toString());
  }

  @GetMapping("/audit")
  Object audit(Principal p, @RequestParam(defaultValue = "") String q) {
    var a = user(p);
    a.require("ADMINISTRATOR", "AUDITOR", "COMPLIANCE_OFFICER");
    return db.queryForList(
        "select * from audit where tenant=? and concat_ws(' ',actor,kind,aggregate_id,detail) ilike"
            + " ? order by seq desc limit 200",
        a.tenant(),
        "%" + q + "%");
  }

  @GetMapping("/verify")
  Object verify(Principal p) {
    var a = user(p);
    a.require("ADMINISTRATOR", "AUDITOR", "COMPLIANCE_OFFICER");
    return db.queryForMap(
        """
        select count(*) entries,coalesce(bool_and(valid),true) valid,
        (select count(*) from accounts a left join (select tenant,account,sum(delta) delta from legs where tenant=? group by 1,2) l
        on l.tenant=a.tenant and l.account=a.id where a.tenant=? and a.balance<>a.opening+coalesce(delta,0)) discrepancies
        from integrity where tenant=?
        """,
        a.tenant(),
        a.tenant(),
        a.tenant());
  }

  @GetMapping("/alerts")
  Object alerts(Principal p) {
    var a = user(p);
    return db.queryForList(
        "select * from alerts where tenant=? and (select notify from members where login=?) order"
            + " by seq desc limit 50",
        a.tenant(),
        a.login());
  }

  @PostMapping("/preferences")
  @Transactional
  public void preferences(Principal p, @RequestParam boolean notify) {
    var a = user(p);
    db.update("update members set notify=? where login=?", notify, a.login());
    events.emit(a, a.login(), "Notifications", Boolean.toString(notify));
  }

  @GetMapping("/members")
  Object members(Principal p, @RequestParam(defaultValue = "") String q) {
    var a = user(p);
    a.require("ADMINISTRATOR");
    return db.queryForList(
        "select login,role,enabled from members where tenant=? and login ilike ? order by login"
            + " limit 150",
        a.tenant(),
        "%" + q + "%");
  }

  record Member(
      @Pattern(regexp = "[a-zA-Z0-9_-]{3,48}") @NotNull String login,
      @NotNull
          @Pattern(
              regexp =
                  "ADMINISTRATOR|FINANCIAL_ANALYST|RISK_MANAGER|COMPLIANCE_OFFICER|AUDITOR|OPERATOR|VIEWER")
          String role,
      boolean enabled,
      @Size(min = 12, max = 60) String password) {}

  @PostMapping("/members")
  @Transactional
  public void member(Principal p, @Valid @RequestBody Member m) {
    var a = user(p);
    a.require("ADMINISTRATOR");
    if (a.login().equals(m.login)) throw Book.conflict("Cannot change own access");
    if (db.update(
            """
            insert into members(login,tenant,role,enabled,password_hash) values(?,?,?,?,?)
            on conflict(login) do update set role=excluded.role,enabled=excluded.enabled,password_hash=coalesce(excluded.password_hash,members.password_hash)
            where members.tenant=excluded.tenant and members.role<>'SUPER_ADMIN'
            """,
            m.login,
            a.tenant(),
            m.role,
            m.enabled,
            m.password == null ? null : new BCryptPasswordEncoder().encode(m.password))
        != 1) throw Book.conflict("Unavailable");
    events.emit(a, m.login, "MemberUpdated", m.role + " enabled=" + m.enabled);
  }

  @GetMapping("/metrics")
  Object metrics(Principal p) {
    var a = user(p);
    a.require("ADMINISTRATOR", "AUDITOR");
    var runtime = Runtime.getRuntime();
    var os =
        (com.sun.management.OperatingSystemMXBean)
            java.lang.management.ManagementFactory.getOperatingSystemMXBean();
    var timers = meters.find("http.server.requests").timers();
    long requests = timers.stream().mapToLong(t -> t.count()).sum();
    return Map.of(
        "CPU %",
        Math.max(0, Math.round(os.getProcessCpuLoad() * 100)),
        "Heap MiB",
        (runtime.totalMemory() - runtime.freeMemory()) / 1048576,
        "GC cycles",
        java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream()
            .mapToLong(g -> g.getCollectionCount())
            .sum(),
        "Requests",
        requests,
        "Mean ms",
        Math.round(
            timers.stream()
                    .mapToDouble(t -> t.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS))
                    .sum()
                / Math.max(1, requests)),
        "HTTP 5xx",
        timers.stream()
            .filter(t -> "SERVER_ERROR".equals(t.getId().getTag("outcome")))
            .mapToLong(t -> t.count())
            .sum(),
        "Outbox",
        db.queryForObject("select count(*) from outbox", Long.class),
        "Kafka events",
        db.queryForObject("select count(*) from alerts where tenant=?", Long.class, a.tenant()));
  }
}
