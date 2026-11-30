package com.isimm.agentgateauthserver.approval;

public class ApprovalAlreadyDecidedException extends RuntimeException {

    public ApprovalAlreadyDecidedException(String message) {
        super(message);
    }
}
