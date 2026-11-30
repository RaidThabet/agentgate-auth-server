package com.isimm.agentgateauthserver.approval;

public class InvalidDecisionException extends RuntimeException {

    public InvalidDecisionException(String message) {
        super(message);
    }
}
