CREATE TABLE urls (
                      id          BIGINT         NOT NULL AUTO_INCREMENT,
                      code        VARCHAR(30)    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NULL,
                      long_url    VARCHAR(2048)  NOT NULL,
                      expires_at  DATETIME(6)    NULL,
                      created_at  DATETIME(6)    NOT NULL,

                      PRIMARY KEY (id),
                      CONSTRAINT uk_urls_code UNIQUE (code)
);