-- The organisation a volunteer works for, and the one a trainee's job is at.
alter table volunteers
    add column organisation_id text
        constraint volunteers_organisation_fk references organisations;
alter table employment_history
    add column organisation_id text
        constraint employment_history_organisation_fk references organisations;

create index volunteers_organisation_idx on volunteers (organisation_id);
create index employment_history_organisation_idx on employment_history (organisation_id);
