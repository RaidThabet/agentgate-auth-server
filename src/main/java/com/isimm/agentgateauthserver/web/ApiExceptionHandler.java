package com.isimm.agentgateauthserver.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.isimm.agentgateauthserver.agent.AgentNotFoundException;
import com.isimm.agentgateauthserver.agent.UnknownScopeException;
import com.isimm.agentgateauthserver.approval.ApprovalAlreadyDecidedException;
import com.isimm.agentgateauthserver.approval.ApprovalNotFoundException;
import com.isimm.agentgateauthserver.approval.InvalidDecisionException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(UnknownScopeException.class)
    ResponseEntity<Map<String, String>> unknownScope(UnknownScopeException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(InvalidDecisionException.class)
    ResponseEntity<Map<String, String>> invalidDecision(InvalidDecisionException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler({AgentNotFoundException.class, ApprovalNotFoundException.class})
    ResponseEntity<Map<String, String>> notFound(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(ApprovalAlreadyDecidedException.class)
    ResponseEntity<Map<String, String>> conflict(ApprovalAlreadyDecidedException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", "Validation failed"));
    }
}
