document.addEventListener('DOMContentLoaded', () => {
    // 1. Mobile public navbar toggle
    const mobileToggle = document.getElementById('mobileMenuToggle');
    const navLinks = document.getElementById('primaryNavLinks');
    const navActions = document.getElementById('primaryNavActions');

    if (mobileToggle && navLinks) {
        mobileToggle.addEventListener('click', () => {
            navLinks.classList.toggle('open');
            if (navActions) {
                navActions.classList.toggle('open');
            }
        });
    }

    // 2. Highlight active top navigation link based on URL path
    if (navLinks) {
        const path = window.location.pathname;
        navLinks.querySelectorAll('.nav-link').forEach(link => {
            const href = link.getAttribute('href');
            if (!href) return;
            if (href === '/' && path === '/') {
                link.classList.add('active');
            } else if (href !== '/' && path.startsWith(href)) {
                link.classList.add('active');
            }
        });
    }

    // 3. Dashboard mobile sidebar toggle
    const sidebarToggle = document.getElementById('sidebarToggleBtn');
    const sidebar = document.getElementById('dashboardSidebar');
    if (sidebarToggle && sidebar) {
        sidebarToggle.addEventListener('click', () => {
            sidebar.classList.toggle('open');
        });
    }

    // 4. Select-all checkbox for bulk attendance
    const selectAllBox = document.getElementById('selectAllParticipants');
    if (selectAllBox) {
        selectAllBox.addEventListener('change', (e) => {
            document.querySelectorAll('.participant-checkbox').forEach(cb => {
                if (!cb.disabled) {
                    cb.checked = e.target.checked;
                }
            });
        });
    }

    // 5. Confirmation prompts on critical actions
    document.querySelectorAll('form[data-confirm]').forEach(form => {
        form.addEventListener('submit', (e) => {
            const msg = form.getAttribute('data-confirm');
            if (msg && !window.confirm(msg)) {
                e.preventDefault();
            }
        });
    });

    // 6. File upload client-side size validation (5 MB)
    document.querySelectorAll('input[type="file"][data-max-mb]').forEach(input => {
        input.addEventListener('change', () => {
            const maxMb = parseFloat(input.getAttribute('data-max-mb') || '5');
            if (input.files && input.files[0]) {
                const sizeMb = input.files[0].size / (1024 * 1024);
                if (sizeMb > maxMb) {
                    alert(`Selected file (${sizeMb.toFixed(2)} MB) exceeds the ${maxMb} MB maximum limit.`);
                    input.value = '';
                }
            }
        });
    });

    // 7. Password visibility toggle enhancement
    document.querySelectorAll('input[type="password"][data-toggle-password]').forEach(input => {
        const wrapper = document.createElement('div');
        wrapper.className = 'password-field-wrap';
        input.parentNode.insertBefore(wrapper, input);
        wrapper.appendChild(input);

        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'password-toggle-btn';
        btn.textContent = 'Show';
        btn.setAttribute('aria-label', 'Toggle password visibility');
        btn.addEventListener('click', () => {
            const isHidden = input.type === 'password';
            input.type = isHidden ? 'text' : 'password';
            btn.textContent = isHidden ? 'Hide' : 'Show';
        });
        wrapper.appendChild(btn);
    });
});
