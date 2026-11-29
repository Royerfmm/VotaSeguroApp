package com.votaseguro.voterregistry.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "voter_import_errors")
public class VoterImportErrorEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(nullable = false, length = 50)
    private String field;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 255)
    private String message;

    protected VoterImportErrorEntity() {
    }

    VoterImportErrorEntity(int lineNumber, String field, String code, String message) {
        this.lineNumber = lineNumber;
        this.field = field;
        this.code = code;
        this.message = message.length() > 255 ? message.substring(0, 255) : message;
    }

    int getLineNumber() {
        return lineNumber;
    }

    String getField() {
        return field;
    }

    String getCode() {
        return code;
    }

    String getMessage() {
        return message;
    }
}
