/* EduVault - UI interactions (progressive enhancement only). */
(function () {
    'use strict';

    /* ------------------------------ Sidebar ------------------------------ */
    var sidebar = document.getElementById('appSidebar');
    var toggle = document.getElementById('sidebarToggle');
    var scrim = document.getElementById('sidebarScrim');
    var COLLAPSE_KEY = 'sr.sidebar.collapsed';
    var desktopQuery = window.matchMedia('(min-width: 901px)');

    function isDesktop() {
        return desktopQuery.matches;
    }

    function applyCollapsed(collapsed) {
        document.body.classList.toggle('is-sidebar-collapsed', Boolean(collapsed) && isDesktop());
        if (toggle) {
            toggle.setAttribute('aria-expanded', String(isDesktop() && !collapsed));
        }
    }

    function closeSidebar() {
        if (!sidebar) {
            return;
        }
        sidebar.classList.remove('is-open');
        if (scrim) {
            scrim.classList.remove('is-visible');
        }
        if (toggle) {
            toggle.setAttribute('aria-expanded', String(isDesktop() && !document.body.classList.contains('is-sidebar-collapsed')));
        }
    }

    applyCollapsed(window.localStorage && window.localStorage.getItem(COLLAPSE_KEY) === '1');

    if (toggle && sidebar) {
        toggle.addEventListener('click', function () {
            if (isDesktop()) {
                var collapsed = !document.body.classList.contains('is-sidebar-collapsed');
                applyCollapsed(collapsed);
                if (window.localStorage) {
                    window.localStorage.setItem(COLLAPSE_KEY, collapsed ? '1' : '0');
                }
                return;
            }
            var open = sidebar.classList.toggle('is-open');
            toggle.setAttribute('aria-expanded', String(open));
            if (scrim) {
                scrim.classList.toggle('is-visible', open);
            }
        });
    }
    if (scrim) {
        scrim.addEventListener('click', closeSidebar);
    }
    document.addEventListener('keydown', function (event) {
        if (event.key === 'Escape') {
            closeSidebar();
        }
    });
    if (desktopQuery.addEventListener) {
        desktopQuery.addEventListener('change', function () {
            closeSidebar();
            applyCollapsed(window.localStorage && window.localStorage.getItem(COLLAPSE_KEY) === '1');
        });
    }

    /* -------------------------- Password toggle -------------------------- */
    var passwordToggle = document.getElementById('passwordToggle');
    var passwordInput = document.getElementById('password');
    if (passwordToggle && passwordInput) {
        passwordToggle.addEventListener('click', function () {
            var show = passwordInput.getAttribute('type') === 'password';
            passwordInput.setAttribute('type', show ? 'text' : 'password');
            passwordToggle.classList.toggle('is-visible', show);
            passwordToggle.setAttribute('aria-pressed', String(show));
            passwordToggle.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
            passwordInput.focus();
        });
    }

    /* ------------------------------ Toasts ------------------------------- */
    var stack = document.getElementById('toastStack');
    if (stack) {
        Array.prototype.forEach.call(stack.querySelectorAll('.app-toast'), function (toast) {
            var dismiss = function () {
                toast.classList.add('is-leaving');
                window.setTimeout(function () {
                    if (toast.parentNode) {
                        toast.parentNode.removeChild(toast);
                    }
                }, 220);
            };
            var close = toast.querySelector('[data-dismiss-toast]');
            if (close) {
                close.addEventListener('click', dismiss);
            }
            window.setTimeout(dismiss, 6000);
        });
    }

    /* --------------------------- Delete modal ---------------------------- */
    var deleteForm = document.getElementById('deleteForm');
    var deleteName = document.getElementById('deleteStudentName');
    var deleteRegistration = document.getElementById('deleteStudentRegistration');

    Array.prototype.forEach.call(document.querySelectorAll('[data-delete-button]'), function (button) {
        button.addEventListener('click', function () {
            var id = button.getAttribute('data-student-id');
            if (deleteForm && id) {
                deleteForm.setAttribute('action', '/students/' + encodeURIComponent(id) + '/delete');
            }
            if (deleteName) {
                deleteName.textContent = button.getAttribute('data-student-name') || 'this student';
            }
            if (deleteRegistration) {
                deleteRegistration.textContent = button.getAttribute('data-student-registration') || '';
            }
        });
    });

    /* ------------------- Department -> program cascade ------------------- */
    function wireCascade(deptSelect, programSelect) {
        if (!deptSelect || !programSelect) {
            return;
        }
        var options = Array.prototype.slice.call(programSelect.querySelectorAll('option[data-department]'));

        function apply(preserveSelection) {
            var department = deptSelect.value;
            var current = programSelect.value;
            options.forEach(function (option) {
                var matches = !department || option.getAttribute('data-department') === department;
                option.hidden = !matches;
                option.disabled = !matches;
            });
            if (preserveSelection && current) {
                var stillValid = options.some(function (option) {
                    return option.value === current && !option.disabled;
                });
                if (!stillValid) {
                    programSelect.value = '';
                }
            }
        }

        deptSelect.addEventListener('change', function () {
            apply(true);
        });
        apply(false);
    }

    wireCascade(
        document.querySelector('[data-department-select]'),
        document.querySelector('[data-program-select]')
    );

    /* --------------------------- Loading state --------------------------- */
    // Never disable the submit button here: disabling the submitter while the browser
    // is starting the submission can cancel it, which made login clicks do nothing.
    Array.prototype.forEach.call(document.querySelectorAll('form[data-loading]'), function (form) {
        var submitting = false;
        form.addEventListener('submit', function (event) {
            if (form.checkValidity && !form.checkValidity()) {
                return; // let the browser show native messages
            }
            if (submitting || (event.submitter && event.submitter.disabled)) {
                event.preventDefault();
                return;
            }
            submitting = true;
            var buttons = form.querySelectorAll('button[type="submit"]');
            Array.prototype.forEach.call(buttons, function (button) {
                button.classList.add('is-loading');
                button.setAttribute('aria-busy', 'true');
                button.setAttribute('aria-disabled', 'true');
            });
        });
    });
}());

document.querySelector('.side-link.is-active')?.setAttribute('aria-current', 'page');
const filterButton = document.querySelector('#moreFilters');
if (filterButton) {
    const extras = ['registrationNumber', 'firstName', 'lastName', 'email', 'academicYear', 'semester']
        .map(id => document.getElementById(id));
    function expand(open) {
        extras.forEach(input => input.closest('.field').hidden = !open);
        filterButton.setAttribute('aria-expanded', String(open));
        filterButton.textContent = open ? 'Fewer filters' : 'More filters';
    }
    document.querySelector('#filterForm .filter-actions').prepend(filterButton);
    filterButton.classList.remove('mb-3');
    filterButton.onclick = () => expand(filterButton.getAttribute('aria-expanded') !== 'true');
    expand(extras.some(input => input.value));
}
document.querySelectorAll('.student-form, form:has(#prompt), form:has(#title)').forEach(form => {
    let changed = false;
    form.addEventListener('input', () => changed = true);
    form.addEventListener('submit', () => changed = false);
    window.addEventListener('beforeunload', event => {
        if (changed) {
            event.preventDefault();
            event.returnValue = true;
        }
    });
});

// Keep the last directory query in this tab when opening and editing a record.
if (location.pathname === '/students') {
    sessionStorage.setItem('directoryQuery', location.search);
} else if (/^\/students\/\d+/.test(location.pathname)) {
    const query = sessionStorage.getItem('directoryQuery');
    if (query) {
        document.querySelectorAll('main a[href="/students"]').forEach(link => link.search = query);
    }
}

const picker = document.querySelector('#importCsv input[type=file]');
if (picker) {
    const meta = document.querySelector('#file-meta');
    picker.onchange = () => {
        const file = picker.files[0];
        picker.setCustomValidity(file && file.size > Number(picker.dataset.mb) * 1024 * 1024
            ? 'Select a CSV up to ' + picker.dataset.mb + ' MB.' : '');
        if (!picker.validity.valid && file) picker.reportValidity();
        meta.hidden = !file;
        if (file) meta.querySelector('span').textContent = file.name + ' · ' + Math.ceil(file.size / 1024) + ' KB';
    };
    meta.querySelector('button').onclick = () => {
        picker.value = '';
        picker.onchange();
        picker.focus();
    };
}
const course = document.querySelector('#course-choice');
if (course) {
    course.onchange = () => {
        const limit = Number(course.selectedOptions[0]?.dataset.limit || 0);
        const semester = course.form.elements.semester;
        for (const option of semester.options) option.disabled = Number(option.value) > limit;
        if (Number(semester.value) > limit) semester.value = '';
    };
    course.onchange();
}
const roll = document.querySelector('#roll:has(.segments)');
if (roll) {
    const rows = [...roll.querySelectorAll('tbody tr')];
    function dirty(row) {
        const group = row.querySelector('.segments');
        const choice = group.querySelector(':checked')?.value || '';
        const note = row.querySelector('.remark');
        const changed = choice !== (group.dataset.original || '') || note.value !== (note.dataset.original || '');
        row.classList.toggle('modified', changed);
        row.querySelector('.save-state').textContent = changed ? 'Unsaved' : choice ? 'Saved' : 'Unmarked';
        return changed;
    }
    function refresh() {
        const count = rows.filter(dirty).length;
        document.querySelector('#dirty').textContent = count ? count + ' unsaved changes' : 'Unmarked students are not counted.';
        window.onbeforeunload = count ? e => { e.preventDefault(); e.returnValue = true; } : null;
    }
    roll.oninput = refresh;
    roll.onsubmit = () => { window.onbeforeunload = null; };
    roll.querySelectorAll('[data-bulk]').forEach(button => {
        button.onclick = () => {
            if (rows.some(row => row.querySelector(':checked')) && !confirm('Replace the selected statuses on this page?')) return;
            rows.forEach(row => row.querySelector('input[value="' + button.dataset.bulk + '"][type=radio]').checked = true);
            refresh();
        };
    });
    roll.querySelector('#clear-roll').onclick = () => {
        if (roll.dataset.retry === 'true') {
            window.onbeforeunload = null;
            location.assign(roll.action);
            return;
        }
        roll.reset();
        refresh();
    };
    refresh();
}
