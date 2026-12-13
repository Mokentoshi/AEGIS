alter table members add column subject text unique;
update members set subject='34e1ed28-a1b0-4bdb-bc39-766f32c4157a' where login='agent-4' and tenant='atlas';
create table mail_queue(seq bigint references alerts,recipient text,attempts int default 0,
 due timestamptz default now(),delivered timestamptz,primary key(seq,recipient));
create index mail_pending on mail_queue(due) where delivered is null;
create function enqueue_mail() returns trigger language plpgsql as $$
begin
 if new.kind in ('IncidentCreated','REJECTED','REVERSED') then
 insert into mail_queue(seq,recipient) select new.seq,login from members
 where tenant=new.tenant and role in ('SUPER_ADMIN','RISK_MANAGER','ADMINISTRATOR') and enabled and notify;
 end if;
 return new;
end $$;
create trigger notifications after insert on alerts for each row execute function enqueue_mail();
