(() => {
    const form = document.querySelector('#quizForm');
    const cards = [...form.querySelectorAll('.question-card')];
    const timer = document.querySelector('#timerValue');
    const deadline = Date.now() + Number(timer.textContent) * 1000;
    const previous = document.querySelector('#previous');
    const next = document.querySelector('#next');
    const status = document.querySelector('#saved');
    let current = 0;
    let sending = false;

    const buttons = cards.map((card, index) => {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'btn btn-outline-secondary';
        button.onclick = () => show(index);
        document.querySelector('#navigator').append(button);
        return button;
    });

    function show(index) {
        current = index;
        cards.forEach((card, i) => {
            card.hidden = i !== index;
            const answered = card.querySelector(':checked');
            buttons[i].textContent = (i + 1) + (answered ? ' ✓' : '');
            buttons[i].setAttribute('aria-label', 'Question ' + (i + 1) + (answered ? ', answered' : ', unanswered'));
            buttons[i].setAttribute('aria-current', i === index ? 'step' : 'false');
        });
        previous.disabled = index === 0;
        next.disabled = index === cards.length - 1;
        document.querySelector('#progress').textContent = form.querySelectorAll(':checked').length +
            ' of ' + cards.length + ' answered';
    }
    previous.onclick = () => show(current - 1);
    next.onclick = () => show(current + 1);
    show(0);

    // Serialize writes so an older selection cannot arrive after a newer one.
    const pending = new Map();
    let saving = false;
    async function save() {
        if (saving || !pending.size) return;
        saving = true;
        status.textContent = 'Saving…';
        try {
            while (pending.size) {
                const [question, choice] = pending.entries().next().value;
                const response = await fetch(form.action.replace(/submit$/, 'draft'), {
                    method: 'POST',
                    body: new URLSearchParams({question, choice, _csrf: form.elements._csrf.value}),
                    signal: AbortSignal.timeout(8000)
                });
                if (response.status !== 204) throw new Error();
                if (pending.get(question) === choice) pending.delete(question);
            }
            status.textContent = 'Answers saved';
        } catch {
            status.textContent = 'Unsaved changes. Check your connection or sign in again.';
        } finally {
            saving = false;
        }
    }
    form.addEventListener('change', event => {
        pending.set(event.target.name.slice(2), event.target.value);
        show(current);
        save();
    });
    window.addEventListener('online', save);
    document.addEventListener('visibilitychange', tick);

    form.addEventListener('submit', event => {
        if (sending || (Date.now() < deadline && !confirm('Submit this attempt? Answers cannot be changed afterwards.'))) {
            event.preventDefault();
            return;
        }
        sending = true;
    });
    function tick() {
        const remaining = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
        timer.textContent = [Math.floor(remaining / 60), remaining % 60].map(n => String(n).padStart(2, '0')).join(':');
        timer.classList.toggle('urgent', remaining <= 60);
        if (!remaining && !sending) form.requestSubmit();
    }
    setInterval(tick, 1000);
    tick();
})();
