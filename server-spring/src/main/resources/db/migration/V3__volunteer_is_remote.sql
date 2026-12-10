-- Whether the volunteer lives outside the Netherlands.
alter table volunteers
    add column is_remote boolean not null default false;
