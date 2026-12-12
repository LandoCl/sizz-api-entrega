CREATE TABLE administrative_document (
    id UUID PRIMARY KEY,
    storage_key VARCHAR(200) NOT NULL UNIQUE,
    document_type VARCHAR(24) NOT NULL,
    folio VARCHAR(100),
    uploaded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (document_type, folio),
    CHECK ((document_type = 'PRIVACY_NOTICE' AND folio IS NULL)
        OR (document_type = 'OFFICIAL_LETTER' AND folio IS NOT NULL))
);

CREATE INDEX idx_administrative_document_latest
    ON administrative_document (document_type, uploaded_at DESC, id DESC);
