
alter table volunteer_verification_session add column review_status_1 VARCHAR(20);
update volunteer_verification_session
set review_status_1 = case review_status
    when 0 then 'Approved'
    when 1 then 'Rejected'
    when 2 then 'Pending'
end;

alter table volunteer_verification_session add constraint review_status_check check
(review_status_1 in ('Approved', 'Rejected', 'Pending'));

alter table volunteer_verification_session drop column review_status;

alter table volunteer_verification_session RENAME column review_status_1 to review_status;
