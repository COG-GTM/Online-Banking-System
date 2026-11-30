package com.userfront.controller;

import java.security.Principal;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import javax.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.WebUtils;

import com.userfront.domain.User;
import com.userfront.erica.EricaAuditUnavailableException;
import com.userfront.erica.EricaInsightsResponse;
import com.userfront.erica.EricaPendingAction;
import com.userfront.erica.EricaReply;
import com.userfront.erica.EricaService;
import com.userfront.service.UserService;

@RestController
@RequestMapping("/erica")
public class EricaController {

    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final String PENDING_ACTIONS = "erica.pendingActions";

    private final EricaService ericaService;
    private final UserService userService;

    public EricaController(EricaService ericaService, UserService userService) {
        this.ericaService = ericaService;
        this.userService = userService;
    }

    @GetMapping("/insights")
    public EricaInsightsResponse insights(Principal principal, HttpSession session) {
        return ericaService.insights(currentUser(principal), session.getId());
    }

    @PostMapping(value = "/messages")
    public ResponseEntity<?> message(@RequestBody Map<String, Object> body,
                                     Principal principal, HttpSession session) {
        Object raw = body.get("text");
        String text = raw instanceof String ? (String) raw : null;
        if (text == null || text.trim().isEmpty() || text.length() > MAX_MESSAGE_LENGTH) {
            return ResponseEntity.badRequest().body(error("Message must be 1 to " + MAX_MESSAGE_LENGTH + " characters."));
        }
        EricaReply reply = ericaService.respond(currentUser(principal), session.getId(), text.trim());
        remember(session, principal, reply);
        return ResponseEntity.ok(reply);
    }

    @PostMapping(value = "/card/lock")
    public ResponseEntity<?> lockCard(@RequestBody Map<String, Object> body,
                                      Principal principal, HttpSession session) {
        return changeLock(body, principal, session, "LOCK_CARD");
    }

    @PostMapping(value = "/card/unlock")
    public ResponseEntity<?> unlockCard(@RequestBody Map<String, Object> body,
                                        Principal principal, HttpSession session) {
        return changeLock(body, principal, session, "UNLOCK_CARD");
    }

    @ExceptionHandler(EricaAuditUnavailableException.class)
    public ResponseEntity<Map<String, String>> auditUnavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(error("Erica can't make that change right now. Please try again later."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> malformedRequest() {
        return ResponseEntity.badRequest().body(error("Erica couldn't read that request."));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> unexpectedError() {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(error("Something went wrong and Erica couldn't finish that. Please try again."));
    }

    private ResponseEntity<?> changeLock(Map<String, Object> body, Principal principal, HttpSession session, String type) {
        if (!Boolean.TRUE.equals(body.get("confirmed"))) {
            return ResponseEntity.badRequest().body(error("Please confirm this change."));
        }
        // One confirmation, one change: check-and-consume is serialized per session.
        synchronized (WebUtils.getSessionMutex(session)) {
            Map<String, EricaPendingAction> pending = pendingActions(session);
            EricaPendingAction action = pending.get(type);
            if (action == null || !action.getConfirmationId().equals(body.get("confirmationId"))
                    || !action.getUsername().equals(principal.getName())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(error("That request has expired. Please ask Erica again."));
            }
            pending.clear();
            session.setAttribute(PENDING_ACTIONS, pending);
            EricaReply reply;
            try {
                reply = ericaService.setCardLocked(currentUser(principal), session.getId(), action);
            } catch (EricaAuditUnavailableException e) {
                Map<String, EricaPendingAction> current = pendingActions(session);
                current.putIfAbsent(type, action);
                session.setAttribute(PENDING_ACTIONS, current);
                throw e;
            }
            remember(session, principal, reply);
            return ResponseEntity.ok(reply);
        }
    }

    private void remember(HttpSession session, Principal principal, EricaReply reply) {
        if (reply.getAction() != null && reply.getAction().getConfirmationId() != null) {
            Map<String, EricaPendingAction> pending = pendingActions(session);
            pending.put(reply.getAction().getType(), new EricaPendingAction(reply.getAction().getType(),
                    reply.getAction().getConfirmationId(), reply.getCorrelationId(), principal.getName()));
            session.setAttribute(PENDING_ACTIONS, pending);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, EricaPendingAction> pendingActions(HttpSession session) {
        Object value = session.getAttribute(PENDING_ACTIONS);
        return value instanceof Map ? (Map<String, EricaPendingAction>) value : new HashMap<String, EricaPendingAction>();
    }

    private User currentUser(Principal principal) {
        return userService.findByUsername(principal.getName());
    }

    private static Map<String, String> error(String message) {
        return Collections.singletonMap("error", message);
    }
}
