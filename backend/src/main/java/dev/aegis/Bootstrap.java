package dev.aegis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "demo", havingValue = "true")
class Bootstrap implements ApplicationRunner {
  final JdbcTemplate db;

  @Value("${DEMO_PASSWORD}")
  String password;

  @Value("${SEED_USERS:120}")
  int users;

  @Value("${SEED_ACCOUNTS:80}")
  int accounts;

  @Value("${SEED_TX:1800}")
  int count;

  Bootstrap(JdbcTemplate db) {
    this.db = db;
  }

  @Transactional
  public void run(ApplicationArguments args) {
    if (db.queryForObject("select count(*) from tenants", Long.class) > 0) return;
    if (password.length() < 12 || accounts < 8 || count > 1000000 || users < 3)
      throw new IllegalArgumentException("Invalid demo settings");
    db.update("insert into tenants values ('atlas','Atlas Capital'),('north','North Labs')");
    var hash = new BCryptPasswordEncoder().encode(password);
    db.update(
        "insert into members(login,tenant,role,password_hash) values"
            + " ('admin','atlas','SUPER_ADMIN',?),('viewer','atlas','VIEWER',?),('north','north','ADMINISTRATOR',?)",
        hash,
        hash,
        hash);
    db.update(
        "insert into members(login,tenant,role) select 'agent-'||i,'atlas','OPERATOR' from"
            + " generate_series(4,?) i",
        users);
    db.update(
        """
        insert into accounts(tenant,id,label,currency,opening,balance)
        select 'atlas','AC-'||(1000+i),(array['Vertex','Nova','Aurora','Cobalt','Meridian','Cascade','Orbit','Solstice'])[1+i%8]||' '||i,
        case when i<=? then 'USD' when i%2=0 then 'EUR' else 'GBP' end,10000000,10000000 from generate_series(1,?) i
        """,
        accounts * 3 / 4, accounts);
    db.update(
        "insert into accounts(tenant,id,label,currency,opening,balance)"
            + " values('north','AC-1001','North Main','USD',500,500)");
    db.update(
        "update members set subject='34e1ed28-a1b0-4bdb-bc39-766f32c4157a',role='FINANCIAL_ANALYST'"
            + " where login='agent-4'");
    for (var rule : Risk.defaults())
      db.update("insert into rules select id,?,? from tenants", rule.name(), rule.weight());
    // Rotate over even pairs to keep the large seed balanced.
    db.update(
        """
        insert into transfers
        select 'atlas','TX-'||(1000000+i),'seed',i::text,'AC-'||(1001+idx),'AC-'||(1001+(idx # 1)),
        case when i%23=0 then 27000 else (1000+(i::bigint*7919)%490000)/100.0 end,'USD',
        (array['US','GB','DE','SG','JP','CA','BR','AU','FR'])[1+i%9],
        case when i%23=0 then 75 when i%17=0 then 95 else i*13%45 end,
        case when i%23=0 then 'Large amount, Geographic change' when i%17=0 then 'Velocity, Duplicate' else 'Baseline' end,
        case when i%23=0 then 'UNDER_REVIEW' when i%17=0 then 'REJECTED' else 'COMPLETED' end,
        date_trunc('minute',now()) - interval '30 days' * ((?-i)::float8 / greatest(?,1))
        from (select i,(i-1)%? idx from generate_series(1,?) i) s
        """,
        count, count, accounts * 3 / 8 * 2, count);
    db.update(
        "insert into journal select tenant,id,false,src,dst,amount,currency,created from transfers"
            + " where state='COMPLETED'");
    db.update(
        "insert into incidents(tenant,id,priority) select tenant,id,'HIGH' from transfers where"
            + " state='UNDER_REVIEW'");
    db.update(
        "update accounts a set reserved=s.total from (select tenant,src,sum(amount) total from"
            + " transfers where state='UNDER_REVIEW' group by tenant,src) s where a.tenant=s.tenant"
            + " and a.id=s.src");
    db.update(
        "insert into audit(tenant,actor,aggregate_id,kind,detail,at) select"
            + " tenant,actor,id,state,reasons,created from transfers order by created");
  }
}
