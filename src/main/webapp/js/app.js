(function () {
    // 1. Three-dot dropdown menu
    const wrapper = document.getElementById('navMenu');
    const toggle = document.getElementById('menuToggle');
    const menu = document.getElementById('dropdownMenu');
    if (wrapper && toggle && menu) {
        function closeMenu() {
            menu.classList.remove('is-open');
            toggle.setAttribute('aria-expanded', 'false');
        }
        toggle.addEventListener('click', function (e) {
            e.stopPropagation();
            const isOpen = menu.classList.toggle('is-open');
            toggle.setAttribute('aria-expanded', isOpen ? 'true' : 'false');
        });
        document.addEventListener('click', function (e) {
            if (!wrapper.contains(e.target)) closeMenu();
        });
        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') closeMenu();
        });
    }

    // 2. Site-wide dark/light mode toggle (synced via localStorage + cookie + all open tabs + back/forward)
    const themeBtn = document.getElementById('themeToggle');
    const themeLabel = document.getElementById('themeToggleLabel');

    function applyTheme(theme) {
        if (theme === 'dark') {
            document.documentElement.setAttribute('data-theme', 'dark');
        } else {
            document.documentElement.removeAttribute('data-theme');
        }
        if (themeLabel) {
            themeLabel.textContent = theme === 'dark' ? 'Light Mode' : 'Dark Mode';
        }
    }

    function readStoredTheme() {
        try {
            const saved = localStorage.getItem('astu-theme');
            if (saved === 'dark' || saved === 'light') return saved;
        } catch (e) {}
        return document.documentElement.getAttribute('data-theme') === 'dark' ? 'dark' : 'light';
    }

    function persistTheme(theme) {
        try { localStorage.setItem('astu-theme', theme); } catch (e) {}
        try {
            document.cookie = 'astu_theme=' + theme + '; Path=/; Max-Age=31536000; SameSite=Lax';
        } catch (e) {}
    }

    applyTheme(readStoredTheme());

    if (themeBtn) {
        themeBtn.addEventListener('click', function () {
            const next = document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
            applyTheme(next);
            persistTheme(next);
        });
    }

    // Keep all open tabs synchronized instantly
    window.addEventListener('storage', function (e) {
        if (e.key === 'astu-theme') {
            applyTheme(e.newValue === 'dark' ? 'dark' : 'light');
        }
    });

    // Keep browser Back/Forward cached pages synchronized
    window.addEventListener('pageshow', function () {
        applyTheme(readStoredTheme());
    });

    // 3. Description char counter
    const desc = document.getElementById('description');
    const descCounter = document.getElementById('descCounter');
    if (desc && descCounter) {
        const update = function () { descCounter.textContent = desc.value.length + ' / 1000'; };
        update();
        desc.addEventListener('input', update);
    }

    // 4. Image upload preview + drag/drop
    const imageInput = document.getElementById('image');
    const uploadZone = document.getElementById('uploadZone');
    const previewBox = document.getElementById('previewBox');
    const imagePreview = document.getElementById('imagePreview');
    if (imageInput && previewBox && imagePreview) {
        imageInput.addEventListener('change', function () {
            const file = this.files && this.files[0];
            if (!file) return;
            const reader = new FileReader();
            reader.onload = function (e) {
                imagePreview.src = e.target.result;
                previewBox.style.display = 'block';
            };
            reader.readAsDataURL(file);
        });
    }
    if (uploadZone) {
        ['dragenter', 'dragover'].forEach(function (ev) {
            uploadZone.addEventListener(ev, function () { uploadZone.classList.add('is-dragover'); });
        });
        ['dragleave', 'drop'].forEach(function (ev) {
            uploadZone.addEventListener(ev, function () { uploadZone.classList.remove('is-dragover'); });
        });
    }

    // 5. Quick-reply chips (Product Details & Chat Room)
    document.querySelectorAll('[data-quick-msg]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            const targetId = btn.getAttribute('data-target-input');
            const input = targetId ? document.getElementById(targetId) : null;
            if (input) {
                input.value = btn.getAttribute('data-quick-msg');
                input.focus();
            }
        });
    });

    // 6. Auto-scroll & live polling in Chat Room
    const chatMessages = document.getElementById('chatMessages');
    if (chatMessages) {
        chatMessages.scrollTop = chatMessages.scrollHeight;
        const convId = chatMessages.getAttribute('data-conversation-id');
        const currentUserId = chatMessages.getAttribute('data-user-id');
        const ctx = chatMessages.getAttribute('data-ctx') || '';

        if (convId && currentUserId) {
            let lastCount = chatMessages.querySelectorAll('.msg-row').length;

            setInterval(function () {
                fetch(ctx + '/chat/messages?id=' + encodeURIComponent(convId), {
                    headers: { 'X-Requested-With': 'XMLHttpRequest' }
                })
                .then(function (r) { return r.ok ? r.json() : null; })
                .then(function (items) {
                    if (!Array.isArray(items) || items.length === lastCount) return;
                    const nearBottom = (chatMessages.scrollHeight - chatMessages.scrollTop - chatMessages.clientHeight) < 80;
                    chatMessages.innerHTML = '';
                    items.forEach(function (m) {
                        const mine = String(m.senderId) === String(currentUserId);
                        const row = document.createElement('div');
                        row.className = 'msg-row ' + (mine ? 'mine' : 'theirs');

                        const bubble = document.createElement('div');
                        bubble.className = 'msg-bubble';
                        bubble.textContent = m.body;

                        const time = document.createElement('div');
                        time.className = 'msg-time';
                        time.textContent = (mine ? 'You' : m.senderName) + ' · ' + m.sentAt;

                        row.appendChild(bubble);
                        row.appendChild(time);
                        chatMessages.appendChild(row);
                    });
                    lastCount = items.length;
                    if (nearBottom) {
                        chatMessages.scrollTop = chatMessages.scrollHeight;
                    }
                })
                .catch(function () {});
            }, 3000);
        }
    }
})();
