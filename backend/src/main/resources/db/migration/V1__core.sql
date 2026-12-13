create table tenants(id text primary key, name text unique not null);
create table members(login text primary key, tenant text references tenants not null, role text not null, enabled boolean default true, notify boolean default true);
create table accounts(
 tenant text references tenants, id text, label text not null, currency char(3) not null,
 opening numeric(20,2) not null, balance numeric(20,2) not null, reserved numeric(20,2) default 0,
 ceiling numeric(20,2) default 50000 check(ceiling>0), active boolean default true, version bigint default 0,
 primary key(tenant,id), check(balance>=reserved and reserved>=0));
create table transfers(
 tenant text, id text, actor text not null, request_key text not null,
 src text not null,dst text not null, amount numeric(18,2) not null check(amount>0), currency char(3) not null,
 country char(2) not null, score int not null check(score between 0 and 100), reasons text not null,
 state text not null, created timestamptz not null default now(), primary key(tenant,id),
 unique(tenant,actor,request_key), check(src<>dst),
 foreign key(tenant,src) references accounts,foreign key(tenant,dst) references accounts);
create index recent on transfers(tenant,created desc,id);
create index activity on transfers(tenant,src,created desc);
create index receiver on transfers(tenant,dst,created desc);
create index queue on transfers(tenant,state,created desc);
-- A journal row contains both legs. A partial entry cannot be represented.
create table journal(
 tenant text,id text, reversal boolean, debit text not null, credit text not null,
 amount numeric(18,2) not null check(amount>0), currency char(3) not null, posted timestamptz default now(),
 primary key(tenant,id,reversal), foreign key(tenant,id) references transfers,
 foreign key(tenant,debit) references accounts,foreign key(tenant,credit) references accounts,check(debit<>credit));
create view legs as select tenant,id,debit account,-amount delta,currency from journal
 union all select tenant,id,credit,amount,currency from journal;
create function post_pair() returns trigger language plpgsql as $$
begin
 if not exists(select from transfers t where t.tenant=new.tenant and t.id=new.id and t.amount=new.amount
 and t.currency=new.currency and t.src=case when new.reversal then new.credit else new.debit end
 and t.dst=case when new.reversal then new.debit else new.credit end) then raise exception 'Invalid pair'; end if;
 update accounts set balance=balance-new.amount,version=version+1 where tenant=new.tenant and id=new.debit and currency=new.currency;
 if not found then raise exception 'Debit currency'; end if;
 update accounts set balance=balance+new.amount,version=version+1 where tenant=new.tenant and id=new.credit and currency=new.currency;
 if not found then raise exception 'Credit currency'; end if;
 return new;
end $$;
create trigger posting after insert on journal for each row execute function post_pair();
create table incidents(tenant text,id text,owner text,stage text default 'OPEN',priority text not null,
 primary key(tenant,id),foreign key(tenant,id) references transfers);
create table rules(tenant text references tenants,name text,weight int check(weight between 0 and 100), primary key(tenant,name));
create table audit(seq bigserial primary key, tenant text references tenants, actor text not null, aggregate_id text not null,
 kind text not null, detail text not null, at timestamptz default clock_timestamp() not null, previous text not null, hash text not null);
create index audit_by_org on audit(tenant,seq desc);
create index history on audit(tenant,aggregate_id,seq);
create table outbox(seq bigint primary key references audit, attempts int default 0, due timestamptz default now());
create function fingerprint(a audit) returns text language sql stable as $$
 select encode(sha256(convert_to(jsonb_build_array(a.previous,a.seq,a.tenant,a.actor,a.aggregate_id,a.kind,a.detail,extract(epoch from a.at))::text,'UTF8')),'hex')
$$;
create function seal() returns trigger language plpgsql as $$
begin
 perform pg_advisory_xact_lock(hashtext(new.tenant));
 new.previous=coalesce((select hash from audit where tenant=new.tenant order by seq desc limit 1),'ROOT');
 new.hash=fingerprint(new);
 return new;
end $$;
create trigger chain before insert on audit for each row execute function seal();
create function immutable() returns trigger language plpgsql as $$begin raise exception 'Append only';end$$;
create trigger keep_audit before update or delete or truncate on audit for each statement execute function immutable();
create trigger keep_journal before update or delete or truncate on journal for each statement execute function immutable();
create view integrity as select tenant,seq,hash=fingerprint(a) and previous=lag(hash,1,'ROOT') over(partition by tenant order by seq) valid from audit a;
