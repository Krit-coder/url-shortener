CREATE TABLE api_keys (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100)  NOT NULL,
    key_hash    VARCHAR(64)   CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    created_at  DATETIME(6)   NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_api_keys_key_hash UNIQUE (key_hash)
);

-- NULL for links created before API keys existed: nobody can manage those
ALTER TABLE urls
    ADD COLUMN owner_id BIGINT NULL,
    ADD CONSTRAINT fk_urls_owner FOREIGN KEY (owner_id) REFERENCES api_keys (id);
