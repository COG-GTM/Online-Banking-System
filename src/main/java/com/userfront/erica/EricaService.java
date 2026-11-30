package com.userfront.erica;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.time.Clock;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.userfront.domain.Bill;
import com.userfront.domain.DebitCard;
import com.userfront.domain.EricaAuditEvent;
import com.userfront.domain.User;

/** Erica on web: scripted intents over the signed-in customer's own data, with RAI audit on every action. */
@Service
public class EricaService {

    private static final String[] DEFAULT_CHIPS = {"Lock my debit card", "Routing number", "Pay a bill"};

    private final EricaIntentMatcher intentMatcher;
    private final EricaInsightService insightService;
    private final DebitCardService debitCardService;
    private final EricaAuditService audit;
    private final Clock clock;
    private final String routingNumber;

    public EricaService(EricaIntentMatcher intentMatcher, EricaInsightService insightService,
                        DebitCardService debitCardService, EricaAuditService audit, Clock clock,
                        @Value("${erica.routing-number:026009593}") String routingNumber) {
        this.intentMatcher = intentMatcher;
        this.insightService = insightService;
        this.debitCardService = debitCardService;
        this.audit = audit;
        this.clock = clock;
        this.routingNumber = routingNumber;
    }

    public EricaInsightsResponse insights(User user, String sessionId) {
        String correlationId = EricaAuditService.newCorrelationId();
        long start = System.currentTimeMillis();
        List<EricaInsight> insights = insightService.insights(user);
        List<String> codes = new ArrayList<>();
        for (EricaInsight i : insights) {
            codes.add("INSIGHT_" + i.getIntent());
        }
        EricaAuditEvent retrieval = audit.newEvent("data_retrieval", null, correlationId, user.getUsername(), sessionId);
        retrieval.setOutputRedacted("sources=primary_transactions,bills");
        retrieval.setOutcome("SUCCESS");
        retrieval.setLatencyMs(System.currentTimeMillis() - start);
        audit.publish(retrieval);

        EricaAuditEvent proactive = audit.newEvent("proactive_insight", null, correlationId, user.getUsername(), sessionId);
        proactive.setParentEventId(retrieval.getEventId());
        proactive.setPromptTemplateId("erica.web.insights_home");
        proactive.setPromptTemplateVersion("1");
        proactive.setOutputRedacted(audit.redact(titles(insights), sensitiveTerms(user)));
        proactive.setRationaleCodes(codes.isEmpty() ? "NO_INSIGHTS" : String.join(",", codes));
        proactive.setOutcome(insights.isEmpty() ? "NO_INSIGHTS" : "AVAILABLE");
        proactive.setLatencyMs(System.currentTimeMillis() - start);
        audit.publish(proactive);

        return new EricaInsightsResponse(correlationId, audit.stateKey(user.getUsername()), greeting(user), insights);
    }

    public EricaReply respond(User user, String sessionId, String text) {
        String correlationId = EricaAuditService.newCorrelationId();
        long start = System.currentTimeMillis();
        List<String> sensitive = sensitiveTerms(user);
        EricaIntentMatcher.Match match = intentMatcher.match(text);
        EricaIntent intent = match.getIntent();

        EricaAuditEvent classification = audit.newEvent("intent_classification", intent, correlationId, user.getUsername(), sessionId);
        if (intent != EricaIntent.PII_BLOCKED) {
            classification.setInputHash(audit.hashInput(text));
        }
        classification.setInputRedacted(intent == EricaIntent.PII_BLOCKED ? "[BLOCKED_INPUT]" : audit.redact(text, sensitive));
        classification.setRationaleCodes(match.getRationaleCode());
        classification.setOutcome("SUCCESS");
        classification.setLatencyMs(System.currentTimeMillis() - start);
        audit.publish(classification);

        EricaReply reply;
        if (intent == EricaIntent.PII_BLOCKED) {
            reply = new EricaReply(intent)
                    .say("For your security, please don't type passwords, PINs, or card, account or Social Security numbers here.")
                    .chips(DEFAULT_CHIPS);
            EricaAuditEvent block = audit.newEvent("guardrail_block", intent, correlationId, user.getUsername(), sessionId);
            block.setParentEventId(classification.getEventId());
            block.setGuardrails("PII_INPUT_FILTER:BLOCKED");
            block.setRationaleCodes(match.getRationaleCode());
            block.setOutputRedacted(reply.text());
            block.setOutcome("BLOCKED");
            block.setLatencyMs(System.currentTimeMillis() - start);
            audit.publish(block);
        } else {
            if (needsData(intent)) {
                EricaAuditEvent retrieval = audit.newEvent("data_retrieval", intent, correlationId, user.getUsername(), sessionId);
                retrieval.setParentEventId(classification.getEventId());
                retrieval.setOutputRedacted("sources=" + dataSources(intent));
                retrieval.setOutcome("SUCCESS");
                audit.publish(retrieval);
            }
            reply = build(user, intent);
            String actionType = intent == EricaIntent.FALLBACK ? "fallback" : "response_generation";
            EricaAuditEvent response = audit.newEvent(actionType, intent, correlationId, user.getUsername(), sessionId);
            response.setParentEventId(classification.getEventId());
            response.setRationaleCodes(match.getRationaleCode());
            response.setGuardrails("PII_INPUT_FILTER:PASSED");
            response.setOutputRedacted(audit.redact(reply.text(), sensitive));
            response.setOutcome("SUCCESS");
            response.setLatencyMs(System.currentTimeMillis() - start);
            audit.publish(response);

            stage(user, sessionId, correlationId, response.getEventId(), reply);
        }
        reply.setCorrelationId(correlationId);
        return reply;
    }

    /**
     * Locks or unlocks the card for a staged action the customer confirmed. The AUTHORIZED audit write
     * happens first and the change does not run if it fails; EXECUTED or ERROR is recorded after.
     */
    public EricaReply setCardLocked(User user, String sessionId, EricaPendingAction pending) {
        String correlationId = pending.getCorrelationId();
        long start = System.currentTimeMillis();
        boolean lock = "LOCK_CARD".equals(pending.getType());
        EricaIntent intent = lock ? EricaIntent.LOCK_CARD : EricaIntent.UNLOCK_CARD;
        EricaAuditEvent authorized = audit.newEvent("transaction_executed", intent, correlationId, user.getUsername(), sessionId);
        authorized.setParentEventId(pending.getConfirmationId());
        authorized.setOutputRedacted("action=" + intent.name() + ";customer_confirmed=true");
        authorized.setRationaleCodes("CUSTOMER_CONFIRMED");
        authorized.setCustomerImpact("account_change");
        authorized.setOutcome("AUTHORIZED");
        audit.publishOrFail(authorized);

        DebitCard card;
        try {
            card = debitCardService.setLocked(user, lock);
        } catch (RuntimeException e) {
            EricaAuditEvent failed = audit.newEvent("transaction_executed", intent, correlationId, user.getUsername(), sessionId);
            failed.setParentEventId(authorized.getEventId());
            failed.setCustomerImpact("account_change");
            failed.setOutcome("ERROR");
            failed.setError(e.getClass().getSimpleName());
            failed.setLatencyMs(System.currentTimeMillis() - start);
            audit.publish(failed);
            throw e;
        }

        EricaAuditEvent executed = audit.newEvent("transaction_executed", intent, correlationId, user.getUsername(), sessionId);
        executed.setParentEventId(authorized.getEventId());
        executed.setOutputRedacted("action=" + intent.name() + ";card_locked=" + card.isLocked());
        executed.setCustomerImpact("account_change");
        executed.setOutcome("EXECUTED");
        executed.setLatencyMs(System.currentTimeMillis() - start);
        audit.publish(executed);

        EricaReply reply = new EricaReply(intent);
        if (lock) {
            reply.say("Done. Your debit card ending in " + card.getLastFour() + " is locked.")
                    .say("ATM withdrawals and most purchases are stopped. Recurring payments and some online transactions will continue.");
            reply.setAction(unlockAction(card));
        } else {
            reply.say("Done. Your debit card ending in " + card.getLastFour() + " is unlocked and ready to use.");
        }
        reply.chips("Routing number", "Pay a bill");
        reply.setCorrelationId(correlationId);
        try {
            stage(user, sessionId, correlationId, executed.getEventId(), reply);
        } catch (EricaAuditUnavailableException e) {
            // The card change is committed; without an audited offer, just don't offer the follow-up action.
            reply.setAction(null);
        }
        return reply;
    }

    /** Records a card action offered to the customer; its event id is the one-time confirmation id. */
    private void stage(User user, String sessionId, String correlationId, String parentEventId, EricaReply reply) {
        if (reply.getAction() == null) {
            return;
        }
        EricaIntent intent = EricaIntent.valueOf(reply.getAction().getType());
        EricaAuditEvent staged = audit.newEvent("transaction_staged", intent, correlationId, user.getUsername(), sessionId);
        staged.setParentEventId(parentEventId);
        staged.setOutputRedacted("action=" + reply.getAction().getType() + ";awaiting_customer_confirmation");
        staged.setCustomerImpact("account_change");
        staged.setHumanOversightRequired(true);
        staged.setOutcome("STAGED");
        audit.publishOrFail(staged);
        reply.getAction().setConfirmationId(staged.getEventId());
    }

    private EricaReply build(User user, EricaIntent intent) {
        NumberFormat money = NumberFormat.getCurrencyInstance(Locale.US);
        switch (intent) {
            case LOCK_CARD: {
                DebitCard card = debitCardService.findOrCreate(user);
                if (card.isLocked()) {
                    EricaReply r = new EricaReply(intent)
                            .say("Your debit card ending in " + card.getLastFour() + " is already locked.");
                    r.setAction(unlockAction(card));
                    return r.chips("Routing number", "Pay a bill");
                }
                EricaReply r = new EricaReply(intent)
                        .say("You can lock your debit card ending in " + card.getLastFour() + " to stop ATM withdrawals and most purchases.")
                        .say("Recurring payments and some online transactions will continue.");
                r.setAction(lockAction(card));
                return r.chips("Routing number", "Pay a bill");
            }
            case UNLOCK_CARD: {
                DebitCard card = debitCardService.findOrCreate(user);
                if (!card.isLocked()) {
                    return new EricaReply(intent)
                            .say("Your debit card ending in " + card.getLastFour() + " isn't locked, so there's nothing to unlock.")
                            .chips("Lock my debit card", "Routing number");
                }
                EricaReply r = new EricaReply(intent)
                        .say("Unlocking your debit card ending in " + card.getLastFour() + " lets ATM withdrawals and purchases go through again.");
                r.setAction(unlockAction(card));
                return r.chips("Routing number", "Pay a bill");
            }
            case ROUTING_NUMBER: {
                String acct = user.getPrimaryAccount() == null ? "" : String.valueOf(user.getPrimaryAccount().getAccountNumber());
                String last4 = acct.length() > 4 ? acct.substring(acct.length() - 4) : acct;
                return new EricaReply(intent)
                        .say("The routing number for your checking account is " + routingNumber + ".")
                        .say("Your checking account number ends in " + last4 + ".")
                        .chips("Pay a bill", "Lock my debit card");
            }
            case PAY_BILL: {
                EricaReply r = new EricaReply(intent).say("You can pay a bill by sending money to a saved payee.");
                List<Bill> due = insightService.billsDueSoon(user);
                if (!due.isEmpty()) {
                    r.say(describeBill(due.get(0), money));
                }
                payLink(user, r);
                return r.chips("Bill reminders", "Spend Path");
            }
            case SPEND_PATH: {
                EricaInsightService.MonthlySpend spend = insightService.monthlySpend(user);
                if (spend.getCount() == 0) {
                    return new EricaReply(intent).say("You haven't spent anything from your checking account this month.")
                            .chips("Bill reminders", "Routing number");
                }
                return new EricaReply(intent)
                        .say("So far this month you've spent " + money.format(spend.getTotal()) + " from your checking account across "
                                + spend.getCount() + (spend.getCount() == 1 ? " transaction." : " transactions."))
                        .chips("Subscriptions", "Bill reminders");
            }
            case SUBSCRIPTIONS: {
                EricaInsightService.ChargeSpike spike = insightService.higherThanUsualCharge(user);
                if (spike == null) {
                    return new EricaReply(intent).say("I didn't find any recurring charges that are higher than usual.")
                            .chips("Spend Path", "Bill reminders");
                }
                return new EricaReply(intent)
                        .say("Your latest payment to " + spike.getPayee() + " was " + money.format(spike.getLatest())
                                + ", higher than your usual " + money.format(spike.getUsual()) + ".")
                        .chips("Spend Path", "Pay a bill");
            }
            case BILL_REMINDERS: {
                List<Bill> due = insightService.billsDueSoon(user);
                if (due.isEmpty()) {
                    return new EricaReply(intent).say("You have no bills due in the next " + EricaInsightService.BILL_WINDOW_DAYS + " days.")
                            .chips("Spend Path", "Pay a bill");
                }
                EricaReply r = new EricaReply(intent);
                for (Bill b : due) {
                    r.say(describeBill(b, money));
                }
                payLink(user, r);
                return r.chips("Pay a bill", "Spend Path");
            }
            case BALANCE: {
                BigDecimal checking = user.getPrimaryAccount() == null ? BigDecimal.ZERO : user.getPrimaryAccount().getAccountBalance();
                BigDecimal savings = user.getSavingsAccount() == null ? BigDecimal.ZERO : user.getSavingsAccount().getAccountBalance();
                return new EricaReply(intent)
                        .say("Your checking balance is " + money.format(checking) + " and your savings balance is " + money.format(savings) + ".")
                        .chips("Spend Path", "Bill reminders");
            }
            case HELP:
                return new EricaReply(intent)
                        .say("I can lock or unlock your debit card, find your routing number, help you pay a bill, and show your spending and upcoming bills.")
                        .chips(DEFAULT_CHIPS);
            default:
                return new EricaReply(EricaIntent.FALLBACK)
                        .say("Sorry, I can't help with that yet. Here are some things I can do:")
                        .chips(DEFAULT_CHIPS);
        }
    }

    private static EricaReply.Action lockAction(DebitCard card) {
        return new EricaReply.Action("LOCK_CARD", "Lock my card",
                "Lock your debit card ending in " + card.getLastFour()
                        + "? ATM withdrawals and most purchases will stop until you unlock it. You can unlock it here at any time.",
                "Lock card ending in " + card.getLastFour());
    }

    private static EricaReply.Action unlockAction(DebitCard card) {
        return new EricaReply.Action("UNLOCK_CARD", "Unlock my card",
                "Unlock your debit card ending in " + card.getLastFour() + "? ATM withdrawals and purchases will work again.",
                "Unlock card ending in " + card.getLastFour());
    }

    private static void payLink(User user, EricaReply reply) {
        if (user.getRecipientList() == null || user.getRecipientList().isEmpty()) {
            reply.say("First, add the company or person you're paying as a payee.");
            reply.setLink(new EricaReply.Link("Add a payee", "/transfer/recipient"));
        } else {
            reply.setLink(new EricaReply.Link("Pay a bill", "/transfer/toSomeoneElse"));
        }
    }

    private String describeBill(Bill bill, NumberFormat money) {
        SimpleDateFormat fmt = new SimpleDateFormat("EEE, MMM d", Locale.US);
        fmt.setTimeZone(java.util.TimeZone.getTimeZone(clock.getZone()));
        return bill.getPayee() + ": " + money.format(bill.getAmount()) + " due " + fmt.format(bill.getDueDate()) + ".";
    }

    String greeting(User user) {
        int hour = LocalTime.now(clock).getHour();
        String part = hour < 12 ? "morning" : hour < 17 ? "afternoon" : "evening";
        String name = user.getFirstName() == null ? "" : ", " + user.getFirstName();
        return "Good " + part + name + ".";
    }

    private List<String> sensitiveTerms(User user) {
        List<String> terms = new ArrayList<>(Arrays.asList(user.getFirstName(), user.getLastName(), user.getUsername()));
        terms.addAll(insightService.payeeNames(user));
        return terms;
    }

    private static String titles(List<EricaInsight> insights) {
        List<String> parts = new ArrayList<>();
        for (EricaInsight i : insights) {
            parts.add(i.getTitle() + ": " + i.getDetail());
        }
        return String.join(" | ", parts);
    }

    private static boolean needsData(EricaIntent intent) {
        return intent != EricaIntent.HELP && intent != EricaIntent.FALLBACK;
    }

    private static String dataSources(EricaIntent intent) {
        switch (intent) {
            case LOCK_CARD:
            case UNLOCK_CARD:
                return "debit_card";
            case ROUTING_NUMBER:
                return "primary_account";
            case BALANCE:
                return "primary_account,savings_account";
            case PAY_BILL:
            case BILL_REMINDERS:
                return "bills";
            default:
                return "primary_transactions";
        }
    }
}
