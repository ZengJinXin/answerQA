CREATE KEYSPACE IF NOT EXISTS smart_qa
WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1};

USE smart_qa;

CREATE TABLE IF NOT EXISTS chat_message (
    conversation_id text,
    created_at timestamp,
    role text,
    content text,
    PRIMARY KEY ((conversation_id), created_at)
) WITH CLUSTERING ORDER BY (created_at ASC);
