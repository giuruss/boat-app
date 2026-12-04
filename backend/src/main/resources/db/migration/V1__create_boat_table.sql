create table boat (
    id          bigint generated always as identity primary key,
    name        varchar(100)  not null,
    description varchar(1000),
    created_at  timestamp with time zone not null
);
