// Apply the saved appearance before CSS and the first page paint, without
// waiting for the Compose bundle or fonts to load. Keep the default in sync
// with ThemePreference (System when storage is empty or unavailable).
(function () {
    var mode;
    try { mode = window.localStorage.getItem('cdgroup.theme_mode'); } catch (error) { /* Storage can be blocked. */ }
    if (mode !== 'Light' && mode !== 'Dark' && mode !== 'System') mode = 'System';
    var dark = mode === 'Dark' || (mode === 'System' && window.matchMedia('(prefers-color-scheme: dark)').matches);
    document.documentElement.dataset.theme = dark ? 'dark' : 'light';
    var themeColor = document.querySelector('meta[name="theme-color"]');
    if (themeColor) themeColor.content = dark ? '#0b0f19' : '#fafbfd';

    var favicon = document.getElementById('cdgroup-favicon');
    if (favicon) {
        var updateFavicon = function () {
            var href = document.documentElement.dataset.theme === 'dark' ? './favicon.png' : './favicon-light.png';
            if (favicon.getAttribute('href') !== href) favicon.setAttribute('href', href);
        };
        updateFavicon();
        new MutationObserver(updateFavicon).observe(document.documentElement, {
            attributes: true,
            attributeFilter: ['data-theme']
        });
    }
})();

// Kept in a same-origin file so script-src does not need unsafe-inline.
document.addEventListener('error', function (event) {
    if (!event.target || event.target.id !== 'cdgroup-entry') return;
    var startup = document.getElementById('startup');
    if (!startup) return;
    startup.classList.add('failed');
    startup.removeAttribute('aria-label');
    startup.textContent = 'Не удалось загрузить сайт. Обновите страницу.';
}, true);
