(() => {
    const checkbox = document.querySelector('#show-password');
    const password = document.querySelector('#password');
    if (!checkbox || !password) return;

    checkbox.addEventListener('change', () => {
        password.type = checkbox.checked ? 'text' : 'password';
    });
})();
