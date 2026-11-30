
alter table volunteer_verification_session add column status_1 VARCHAR(20);
update volunteer_verification_session
set status_1 = case status
    when 0 then 'Approved'
    when 1 then 'Rejected'
    when 2 then 'Pending';
end;

alter table volunteer_verification_session add constraint review_status_check check
(status_1 in ('Approved', 'Rejected', 'Pending'));

alter table volunteer_verification_session drop column status;

alter table volunteer_verification_session RENAME column status_1 to status;
