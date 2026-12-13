alter table outbox add column trace_id varchar(32);
alter table outbox add column parent_id varchar(16);
