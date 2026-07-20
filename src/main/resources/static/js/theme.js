(() => {
    const storageKey = 'kilink-theme';
    const root = document.documentElement;
    const media = window.matchMedia('(prefers-color-scheme: dark)');

    const readSavedTheme = () => {
        try {
            const value = localStorage.getItem(storageKey);
            return value === 'light' || value === 'dark' ? value : null;
        } catch (_) {
            return null;
        }
    };

    const currentTheme = () => root.dataset.theme || (media.matches ? 'dark' : 'light');

    const updateButtons = () => {
        const dark = currentTheme() === 'dark';
        document.querySelectorAll('[data-theme-toggle]').forEach((button) => {
            const label = dark ? '切换到浅色模式' : '切换到深色模式';
            button.setAttribute('aria-label', label);
            button.setAttribute('title', label);
            button.setAttribute('aria-pressed', String(dark));
        });
    };

    const applyTheme = (theme, persist) => {
        root.dataset.theme = theme;
        if (persist) {
            try {
                localStorage.setItem(storageKey, theme);
            } catch (_) {
                // Theme still applies for the current page when storage is unavailable.
            }
        }
        updateButtons();
    };

    applyTheme(readSavedTheme() || (media.matches ? 'dark' : 'light'), false);

    document.addEventListener('click', (event) => {
        const toggle = event.target.closest('[data-theme-toggle]');
        if (!toggle) return;
        applyTheme(currentTheme() === 'dark' ? 'light' : 'dark', true);
    });

    media.addEventListener?.('change', (event) => {
        if (!readSavedTheme()) applyTheme(event.matches ? 'dark' : 'light', false);
    });
})();
