-- Reference data: support teams and request categories.

insert into teams (id, name) values
    ('11111111-1111-4111-8111-111111111111', 'Service Desk'),
    ('22222222-2222-4222-8222-222222222222', 'Workplace IT');

insert into categories (id, name, active) values
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1', 'Hardware', true),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2', 'Software', true),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa3', 'Network', true),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa4', 'Access & Accounts', true),
    ('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa5', 'Other', true);
