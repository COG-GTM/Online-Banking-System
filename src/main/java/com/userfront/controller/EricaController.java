package com.userfront.controller;

import java.security.Principal;
import java.util.Collections;
import java.util.Map;

import javax.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.userfront.domain.User;
import com.userfront.erica.EricaAuditUnavailableException;
import com.userfront.erica.EricaInsightsResponse;
import com.userfront.erica.EricaReply;
import com.userfront.erica.EricaService;
import com.userfront.service.UserService;

@RestController
@RequestMapping("/erica")
public class EricaController {

    private static final int MAX_MESSAGE_LENGTH = 500;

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

    @PostMapping("/messages")
    public ResponseEntity<?> message(@RequestBody Map<String, String> body, Principal principal, HttpSession session) {
        String text = body.get("text");
        if (text == null || text.trim().isEmpty() || text.length() > MAX_MESSAGE_LENGTH) {
            return ResponseEntity.badRequest().body(error("Message must be 1 to " + MAX_MESSAGE_LENGTH + " characters."));
        }
        return ResponseEntity.ok(ericaService.respond(currentUser(principal), session.getId(), text.trim()));
    }

    @PostMapping("/card/lock")
    public ResponseEntity<?> lockCard(@RequestBody Map<String, Object> body, Principal principal, HttpSession session) {
        return changeLock(body, principal, session, true);
    }

    @PostMapping("/card/unlock")
    public ResponseEntity<?> unlockCard(@RequestBody Map<String, Object> body, Principal principal, HttpSession session) {
        return changeLock(body, principal, session, false);
    }

    @ExceptionHandler(EricaAuditUnavailableException.class)
    public ResponseEntity<Map<String, String>> auditUnavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(error("Erica can't make that change right now. Please try again later."));
    }

    private ResponseEntity<?> changeLock(Map<String, Object> body, Principal principal, HttpSession session, boolean lock) {
        if (!Boolean.TRUE.equals(body.get("confirmed"))) {
            return ResponseEntity.badRequest().body(error("Please confirm this change."));
        }
        EricaReply reply = ericaService.setCardLocked(currentUser(principal), session.getId(), lock);
        return ResponseEntity.ok(reply);
    }

    private User currentUser(Principal principal) {
        return userService.findByUsername(principal.getName());
    }

    private static Map<String, String> error(String message) {
        return Collections.singletonMap("error", message);
    }
}
