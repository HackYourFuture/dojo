-- The company is the linked organisation, so its name is no longer kept as text.
alter table volunteers
    drop column company_name;
alter table employment_history
    drop column company_name,
    alter column organisation_id set not null;
