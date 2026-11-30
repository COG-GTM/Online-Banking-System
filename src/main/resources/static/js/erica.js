/* Erica on Web: launcher, insights home and scripted conversation for the accounts dashboard. */
(function () {
    'use strict';

    var root = document.getElementById('erica');
    if (!root) { return; }

    var $ = function (id) { return document.getElementById(id); };
    var launcher = $('erica-launcher'), panel = $('erica-panel'), badge = $('erica-badge');
    var nudge = $('erica-nudge'), home = $('erica-home'), transcript = $('erica-transcript');
    var insightsList = $('erica-insights'), chips = $('erica-chips'), input = $('erica-input');
    var confirmBox = $('erica-confirm'), confirmText = $('erica-confirm-text'), confirmYes = $('erica-confirm-yes');
    var pill = $('erica-insights-pill'), expand = $('erica-expand'), alertRegion = $('erica-alert');
    var body = $('erica-body');

    var csrfHeader = root.getAttribute('data-csrf-header');
    var csrfToken = root.getAttribute('data-csrf-token');
    var stateKey = '';
    var INSIGHT_QUESTIONS = {
        SUBSCRIPTIONS: 'Show my subscriptions and recurring charges',
        SPEND_PATH: 'Show my Spend Path',
        BILL_REMINDERS: 'Show my bill reminders'
    };
    var insightSignature = '', pendingAction = null, actionTrigger = null, busy = false;

    document.body.classList.add('erica-page');

    function request(method, url, payload) {
        var headers = { 'Accept': 'application/json' };
        if (payload) { headers['Content-Type'] = 'application/json'; }
        if (method !== 'GET' && csrfHeader && csrfToken) { headers[csrfHeader] = csrfToken; }
        return fetch(url, {
            method: method, credentials: 'same-origin', headers: headers,
            body: payload ? JSON.stringify(payload) : undefined
        }).then(function (res) {
            var isJson = (res.headers.get('Content-Type') || '').indexOf('application/json') !== -1;
            if (res.ok && (res.redirected || !isJson)) {
                throw new Error('Your session may have ended. Please refresh the page and sign in again.');
            }
            return res.json().catch(function () { return {}; }).then(function (data) {
                if (res.status === 403) {
                    throw new Error('Your session may have ended. Please refresh the page and sign in again.');
                }
                if (!res.ok) {
                    var err = new Error(data.error || 'Erica is unavailable right now. Please try again later.');
                    err.status = res.status;
                    throw err;
                }
                return data;
            });
        });
    }

    function el(tag, className, text) {
        var node = document.createElement(tag);
        if (className) { node.className = className; }
        if (text != null) { node.textContent = text; }
        return node;
    }

    // Tab storage is scoped to the signed-in customer and holds only a hash, never insight text.
    function storage(name, value) {
        if (!stateKey) { return null; }
        var key = 'erica.' + stateKey + '.' + name;
        try {
            if (value === undefined) { return window.sessionStorage.getItem(key); }
            window.sessionStorage.setItem(key, value);
        } catch (e) { /* storage unavailable */ }
        return null;
    }

    /* ---------- E1 launcher, badge and nudge ---------- */

    function setUnread(count) {
        if (count > 0) {
            badge.textContent = String(count);
            badge.hidden = false;
            launcher.setAttribute('aria-label', 'Open Erica, your virtual financial assistant, '
                + count + (count === 1 ? ' new insight' : ' new insights'));
            if (!storage('nudgeDismissed')) { nudge.hidden = false; }
        } else {
            badge.hidden = true;
            nudge.hidden = true;
            launcher.setAttribute('aria-label', 'Open Erica, your virtual financial assistant');
        }
    }

    function isOpen() { return !panel.hidden; }

    function open() {
        panel.hidden = false;
        root.classList.add('erica-open');
        launcher.setAttribute('aria-expanded', 'true');
        launcher.setAttribute('aria-label', 'Minimize Erica');
        storage('seen', insightSignature);
        setTimeout(function () { $('erica-title').focus(); }, 0);
    }

    function close() {
        panel.hidden = true;
        root.classList.remove('erica-open');
        launcher.setAttribute('aria-expanded', 'false');
        setUnread(0);
        setExpanded(false);
        launcher.focus();
    }

    function setExpanded(expanded) {
        panel.classList.toggle('erica-panel--expanded', expanded);
        root.classList.toggle('erica-expanded', expanded);
        expand.setAttribute('aria-pressed', expanded ? 'true' : 'false');
    }

    launcher.addEventListener('click', function () { if (isOpen()) { close(); } else { open(); } });
    $('erica-close').addEventListener('click', close);
    $('erica-nudge-open').addEventListener('click', open);
    $('erica-nudge-dismiss').addEventListener('click', function () {
        nudge.hidden = true;
        storage('nudgeDismissed', '1');
        launcher.focus();
    });
    expand.addEventListener('click', function () {
        setExpanded(expand.getAttribute('aria-pressed') !== 'true');
    });
    root.addEventListener('keydown', function (e) {
        if ((e.key === 'Escape' || e.key === 'Esc') && isOpen()) {
            if (!confirmBox.hidden) { cancelConfirm(); } else { close(); }
            e.preventDefault();
        }
    });

    /* ---------- E2 insights home ---------- */

    function showHome() {
        home.hidden = false;
        transcript.hidden = true;
        pill.setAttribute('aria-current', 'true');
        hideConfirm();
        renderChips([]);
    }

    function showConversation() {
        home.hidden = true;
        transcript.hidden = false;
        pill.removeAttribute('aria-current');
    }

    pill.addEventListener('click', function () { showHome(); pill.focus(); });

    function renderInsights(data) {
        $('erica-greeting').textContent = data.greeting || 'Hello.';
        insightsList.textContent = '';
        var insights = data.insights || [];
        if (!insights.length) {
            insightsList.appendChild(el('li', 'erica-subtle', 'No new insights right now. Ask me anything below.'));
        }
        insights.forEach(function (insight) {
            var li = el('li', 'erica-insight');
            var text = el('div', 'erica-insight-text');
            text.appendChild(el('h3', 'erica-insight-title', insight.title));
            text.appendChild(el('p', 'erica-insight-detail', insight.detail));
            var view = el('button', 'erica-insight-view', 'View');
            view.insertAdjacentHTML('beforeend', '<svg aria-hidden="true" focusable="false" viewBox="0 0 24 24"><path d="M9 6l6 6-6 6"/></svg>');
            view.type = 'button';
            view.setAttribute('aria-label', 'View ' + insight.title);
            view.addEventListener('click', function () { ask(INSIGHT_QUESTIONS[insight.intent] || insight.title); });
            li.appendChild(text);
            li.appendChild(view);
            insightsList.appendChild(li);
        });
        stateKey = data.stateKey || '';
        insightSignature = hash(insights.map(function (i) { return i.intent + ':' + i.detail; }).join('|'));
        if (isOpen()) { storage('seen', insightSignature); }
        var seen = storage('seen');
        setUnread(seen === insightSignature ? 0 : insights.length);
    }

    function hash(text) {
        var h = 5381;
        for (var i = 0; i < text.length; i++) { h = ((h << 5) + h + text.charCodeAt(i)) | 0; }
        return (h >>> 0).toString(36);
    }

    /* ---------- E3 conversation ---------- */

    function addMessage(who, lines, reply) {
        var li = el('li', 'erica-msg erica-msg--' + who);
        li.appendChild(el('span', 'erica-sr-only', who === 'customer' ? 'You said: ' : 'Erica said: '));
        if (who === 'erica') {
            var from = el('span', 'erica-msg-from');
            from.setAttribute('aria-hidden', 'true');
            from.appendChild(el('span', 'erica-mark', 'e'));
            from.appendChild(document.createTextNode('Erica'));
            li.appendChild(from);
        }
        lines.forEach(function (line) { li.appendChild(el('p', null, line)); });
        if (reply && reply.link) {
            var p = el('p');
            var a = el('a', null, reply.link.label);
            a.href = reply.link.href;
            p.appendChild(a);
            li.appendChild(p);
        }
        if (reply && reply.action) {
            var wrap = el('div', 'erica-msg-action');
            var btn = el('button', 'erica-button', reply.action.label);
            btn.type = 'button';
            btn.addEventListener('click', function () { showConfirm(reply.action, btn); });
            wrap.appendChild(btn);
            li.appendChild(wrap);
        }
        transcript.appendChild(li);
        body.scrollTop = body.scrollHeight;
    }

    function renderChips(list) {
        var hadFocus = chips.contains(document.activeElement);
        chips.textContent = '';
        (list || []).forEach(function (label) {
            var chip = el('button', 'erica-chip', label);
            chip.type = 'button';
            chip.addEventListener('click', function () { ask(label); });
            chips.appendChild(chip);
        });
        if (hadFocus) { input.focus(); }
    }

    function setTyping(on) {
        var existing = transcript.querySelector('.erica-typing');
        if (on && !existing) {
            var li = el('li', 'erica-typing', 'Erica is typing…');
            li.setAttribute('aria-hidden', 'true');
            transcript.appendChild(li);
        } else if (!on && existing) {
            existing.parentNode.removeChild(existing);
        }
    }

    function handleReply(reply) {
        showConversation();
        setTyping(false);
        addMessage('erica', reply.messages || [], reply);
        renderChips(reply.quickReplies);
        body.scrollTop = body.scrollHeight;
    }

    function handleError(err) {
        showConversation();
        setTyping(false);
        addMessage('erica', [err.message]);
        alertRegion.textContent = err.message;
    }

    function ask(text) {
        text = (text || '').trim();
        if (!text || busy) { return; }
        if (!isOpen()) { open(); }
        showConversation();
        hideConfirm();
        addMessage('customer', [text]);
        renderChips([]);
        setTyping(true);
        busy = true;
        alertRegion.textContent = '';
        request('POST', '/erica/messages', { text: text })
            .then(handleReply, handleError)
            .then(function () { busy = false; });
    }

    $('erica-form').addEventListener('submit', function (e) {
        e.preventDefault();
        var text = input.value;
        input.value = '';
        ask(text);
        input.focus();
    });

    /* ---------- Confirm step before a card lock/unlock ---------- */

    function showConfirm(action, trigger) {
        pendingAction = action;
        actionTrigger = trigger;
        confirmText.textContent = action.confirm;
        confirmYes.textContent = action.confirmLabel;
        confirmBox.hidden = false;
        body.scrollTop = body.scrollHeight;
        confirmText.focus();
    }

    function hideConfirm() {
        confirmBox.hidden = true;
        pendingAction = null;
    }

    function cancelConfirm() {
        var trigger = actionTrigger;
        hideConfirm();
        addMessage('erica', ["Okay, I didn't change your card."]);
        if (trigger && document.body.contains(trigger)) { trigger.focus(); } else { input.focus(); }
    }

    $('erica-confirm-no').addEventListener('click', cancelConfirm);
    confirmYes.addEventListener('click', function () {
        if (!pendingAction || busy) { return; }
        var action = pendingAction;
        var url = action.type === 'LOCK_CARD' ? '/erica/card/lock' : '/erica/card/unlock';
        hideConfirm();
        if (actionTrigger) { actionTrigger.disabled = true; }
        busy = true;
        setTyping(true);
        request('POST', url, { confirmed: true, confirmationId: action.confirmationId })
            .then(handleReply, function (err) {
                if (actionTrigger) { actionTrigger.disabled = false; }
                handleError(err);
            })
            .then(function () { busy = false; input.focus(); });
    });

    request('GET', '/erica/insights').then(renderInsights, function () {
        $('erica-greeting').textContent = 'Hello.';
        insightsList.textContent = '';
        insightsList.appendChild(el('li', 'erica-subtle', "I can't load your insights right now. Ask me anything below."));
    });
})();
