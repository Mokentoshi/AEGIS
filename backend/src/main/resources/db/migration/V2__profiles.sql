alter table members add column password_hash text;
create table alerts(seq bigint primary key,tenant text not null,kind text not null,aggregate_id text not null,body text not null,at timestamptz not null);
create index alert_by_org on alerts(tenant,seq desc);
