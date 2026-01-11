CREATE TABLE schema_meta (
                             id BIGINT AUTO_INCREMENT PRIMARY KEY,
                             event_code VARCHAR(64),
                             device_type VARCHAR(32),
                             schema_version INT,
                             properties_message VARCHAR(128),
                             status VARCHAR(16)
);

CREATE TABLE schema_descriptor (
                                   schema_id BIGINT PRIMARY KEY,
                                   file_descriptor_set BLOB
);

CREATE TABLE schema_rule (
                             schema_id BIGINT,
                             rule_json CLOB
);
