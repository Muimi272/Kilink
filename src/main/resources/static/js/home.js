(() => {
    const form = document.querySelector('#shorten-form');
    if (!form) return;

    const input = document.querySelector('#target-url');
    const permanentInput = document.querySelector('#permanent-link');
    const expirationInput = document.querySelector('#expiration-days');
    const submitButton = document.querySelector('#shorten-button');
    const message = document.querySelector('#form-message');
    const result = document.querySelector('#short-result');
    const shortLink = document.querySelector('#short-link');
    const openLink = document.querySelector('#open-link');
    const copyButton = document.querySelector('#copy-link');
    let generatedUrl = '';

    const setMessage = (text, isError = false) => {
        message.textContent = text;
        message.classList.toggle('is-error', isError);
    };

    const setBusy = (busy) => {
        submitButton.disabled = busy;
        submitButton.classList.toggle('is-loading', busy);
        submitButton.setAttribute('aria-busy', String(busy));
        input.disabled = busy;
        permanentInput.disabled = busy;
        expirationInput.disabled = busy || permanentInput.checked;
    };

    permanentInput.addEventListener('change', () => {
        expirationInput.disabled = permanentInput.checked;
        if (!permanentInput.checked) expirationInput.focus();
    });

    const parseResponse = async (response) => {
        const contentType = response.headers.get('content-type') || '';
        if (contentType.includes('application/json')) return response.json();
        const text = await response.text();
        return { data: null, message: text || response.statusText };
    };

    const friendlyError = (status, serverMessage) => {
        if (status === 403) return '当前网络地址暂时无法创建短链。';
        if (status === 429) return '创建得有些频繁，请稍后再试。';
        if (status >= 500) return '服务暂时不可用，请稍后再试。';
        if (serverMessage === 'Invalid URL') return '请输入有效的 HTTP 或 HTTPS 地址。';
        return serverMessage && serverMessage !== 'success' ? serverMessage : '短链生成失败，请重试。';
    };

    const isValidUrl = (value) => {
        try {
            const url = new URL(value);
            return url.protocol === 'http:' || url.protocol === 'https:';
        } catch (_) {
            return false;
        }
    };

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const target = input.value.trim();

        if (!target) {
            result.hidden = true;
            setMessage('请输入需要缩短的目标地址。', true);
            input.focus();
            return;
        }
        if (!isValidUrl(target)) {
            result.hidden = true;
            setMessage('请输入以 http:// 或 https:// 开头的有效地址。', true);
            input.focus();
            return;
        }

        const expirationDays = permanentInput.checked ? 0 : Number(expirationInput.value);
        if (!Number.isInteger(expirationDays) || (!permanentInput.checked && expirationDays < 1) || expirationDays > 365) {
            result.hidden = true;
            setMessage('有效期需要是 1 至 365 天的整数。', true);
            expirationInput.focus();
            return;
        }

        setBusy(true);
        setMessage('正在生成…');
        result.hidden = true;

        try {
            const response = await fetch('/new', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
                body: JSON.stringify({ value: { target, expirationDays } })
            });
            const payload = await parseResponse(response);
            if (!response.ok || !payload.data) {
                throw { status: response.status, message: payload.message };
            }

            generatedUrl = new URL(`/${payload.data}`, window.location.origin).href;
            shortLink.href = generatedUrl;
            shortLink.textContent = generatedUrl;
            openLink.href = generatedUrl;
            result.hidden = false;
            setMessage('');
            copyButton.textContent = '复制';
            result.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        } catch (error) {
            const status = Number(error?.status) || 0;
            setMessage(status ? friendlyError(status, error?.message) : '网络连接失败，请检查连接后重试。', true);
        } finally {
            setBusy(false);
        }
    });

    copyButton.addEventListener('click', async () => {
        if (!generatedUrl) return;
        try {
            await navigator.clipboard.writeText(generatedUrl);
        } catch (_) {
            const helper = document.createElement('textarea');
            helper.value = generatedUrl;
            helper.setAttribute('readonly', '');
            helper.style.position = 'fixed';
            helper.style.opacity = '0';
            document.body.append(helper);
            helper.select();
            document.execCommand('copy');
            helper.remove();
        }
        copyButton.textContent = '已复制';
        setTimeout(() => { copyButton.textContent = '复制'; }, 1800);
    });
})();
