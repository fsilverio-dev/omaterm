(function (expectedUrl, provider) {
    if (location.href !== new URL(expectedUrl).href) return true;
    if (document.visibilityState === 'hidden') return false;

    const active = document.activeElement;
    if (active && active !== document.body && active !== document.documentElement) return true;

    // Prefer an explicit send hint. The fallbacks identify the three providers' composers when
    // they expose editing semantics but omit that hint.
    const fallback = {
        CHATGPT: '#prompt-textarea',
        CLAUDE: '.tiptap.ProseMirror',
        GEMINI: 'rich-textarea [contenteditable]'
    }[provider];

    function isVisible(editor) {
        const bounds = editor.getBoundingClientRect();
        if (bounds.width <= 0 || bounds.height <= 0) return false;
        const x = (Math.max(0, bounds.left) + Math.min(innerWidth, bounds.right)) / 2;
        const y = (Math.max(0, bounds.top) + Math.min(innerHeight, bounds.bottom)) / 2;
        if (bounds.right <= 0 || bounds.bottom <= 0 || bounds.left >= innerWidth || bounds.top >= innerHeight ||
            !editor.contains(document.elementFromPoint(x, y))) return false;
        for (let node = editor; node; node = node.parentElement) {
            const style = getComputedStyle(node);
            if (style.visibility !== 'visible' || style.opacity === '0') return false;
        }
        return true;
    }

    const candidates = Array.from(document.querySelectorAll('textarea, [contenteditable]')).filter(editor => {
        const form = editor.closest('form');
        if (!(editor.tagName === 'TEXTAREA' || editor.isContentEditable) ||
            editor.matches(':disabled, [readonly], [aria-disabled="true"], [aria-readonly="true"]') ||
            editor.closest('[hidden], [inert], [aria-hidden="true"], dialog, [role="dialog"], [role="alertdialog"], [aria-modal="true"]') ||
            (form && form.querySelector('input[type="password"], input[type="email"]'))) return false;
        return isVisible(editor);
    });
    const explicit = candidates.filter(editor => editor.matches('[enterkeyhint="send"]'));
    function matchesProviderComposer(editor) {
        if (!fallback || !editor.matches(fallback)) return false;
        if (provider !== 'CLAUDE') return true;
        // TipTap is also used outside the chat. Require a send control in the same local container.
        let container = editor.parentElement;
        for (let depth = 0; container && depth < 5; depth++, container = container.parentElement) {
            if (container.matches('main, [role="main"], body')) break;
            if (container.querySelector('button[data-testid="send-button"], button[aria-label="Send message"]'))
                return true;
        }
        return false;
    }
    const composers = explicit.length ? explicit : candidates.filter(matchesProviderComposer);

    if (!composers.length) return false; // The page may still be mounting the composer.
    if (composers.length === 1) composers[0].focus({preventScroll: true});
    return true;
})
