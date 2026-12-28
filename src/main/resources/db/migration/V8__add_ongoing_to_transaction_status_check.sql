-- Allow the new TransactionStatus value ONGOING on every column that stores it.
--
-- Hibernate generates a CHECK constraint for @Enumerated(STRING) columns when the
-- table is created, and it does not alter that constraint when the enum gains a
-- value, so inserts/updates with 'ONGOING' fail until the constraint is replaced.
--
-- The block drops whatever CHECK constraint currently covers each column (so it
-- does not depend on the generated constraint name), then adds a new one.
-- To cover another entity with a TransactionStatus field, add its
-- (table, column) pair to the VALUES list.

DO $$
DECLARE
    t record;
    c record;
BEGIN
    FOR t IN
        SELECT * FROM (VALUES
            ('verification_payment',    'status'),
            ('project_payment_receipt', 'status')
        ) AS v(tbl, col)
    LOOP
        FOR c IN
            SELECT con.conname
            FROM pg_constraint con
            JOIN pg_class rel     ON rel.oid = con.conrelid
            JOIN pg_attribute att ON att.attrelid = con.conrelid
                                 AND att.attnum = ANY (con.conkey)
            WHERE con.contype = 'c'
              AND rel.relname = t.tbl
              AND rel.relnamespace = current_schema()::regnamespace
              AND att.attname = t.col
        LOOP
            EXECUTE format('ALTER TABLE %I DROP CONSTRAINT %I', t.tbl, c.conname);
        END LOOP;

        EXECUTE format(
            'ALTER TABLE %I ADD CONSTRAINT %I CHECK (%I IN (''PENDING'', ''ONGOING'', ''SUCCESSFUL'', ''FAILED''))',
            t.tbl, t.tbl || '_' || t.col || '_check', t.col
        );
    END LOOP;
END $$;