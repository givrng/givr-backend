DO $$
BEGIN
    IF NOT EXISTS (select 1 from information_schema.columns
    where table_name = 'project' and column_name = 'is_deleted')

    THEN
        alter table if exists project add column is_deleted boolean;
        update project set is_deleted=false;

        alter table if exists project alter column is_deleted set not null;
    end if;
end $$;