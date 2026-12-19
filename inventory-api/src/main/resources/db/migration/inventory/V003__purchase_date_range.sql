-- Stop if stored data already breaks the rule: only the owner knows the correct dates.
DO $$
DECLARE
    offenders text;
BEGIN
    SELECT string_agg(id || ' (' || purchase_date || ')', ', ' ORDER BY id)
      INTO offenders
      FROM items
     WHERE purchase_date > CURRENT_DATE OR purchase_date < DATE '1900-01-01';

    IF offenders IS NOT NULL THEN
        RAISE EXCEPTION 'Correct these purchase dates, then start again: %', offenders
            USING HINT = 'In psql: UPDATE items SET purchase_date = NULL WHERE id = ''<id>'';';
    END IF;
END
$$;

-- A trigger, not a CHECK constraint: PostgreSQL expects CHECK conditions never to depend on
-- the current date. CURRENT_DATE follows the time zone of the session.
CREATE FUNCTION check_purchase_date() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF NEW.purchase_date > CURRENT_DATE OR NEW.purchase_date < DATE '1900-01-01' THEN
        RAISE EXCEPTION 'purchase_date % must be between 1900-01-01 and today', NEW.purchase_date
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END
$$;

CREATE TRIGGER items_check_purchase_date
    BEFORE INSERT OR UPDATE OF purchase_date ON items
    FOR EACH ROW EXECUTE FUNCTION check_purchase_date();
