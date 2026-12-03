-- Claim numbers no longer stop at 999999: pad to at least 6 digits and let them grow.
-- (lpad alone would truncate a 7-digit value, so the pad width is greatest(6, length).)

alter sequence claim_number_seq no maxvalue;

-- 'CLM-XX-YYYY-' (12) + up to 19 digits of a bigint.
alter table claim alter column claim_number type varchar(40);

create or replace function next_claim_number(p_market varchar) returns varchar
    language sql
    volatile
as
$$
select 'CLM-' || p_market || '-' || to_char(now() at time zone 'UTC', 'YYYY') || '-'
           || lpad(s.n::text, greatest(6, length(s.n::text)), '0')
from (select nextval('claim_number_seq') as n) s
$$;
