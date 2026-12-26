export function label(value) {
    return value
        ? value
              .toLowerCase()
              .replaceAll('_', ' ')
              .replace(/^./, char => char.toUpperCase())
        : '—';
}

export function fullName(user) {
    return user ? [user.firstName, user.lastName].filter(Boolean).join(' ') || user.email || '' : '';
}

export function formatDate(value) {
    if (!value) return '—';
    return new Intl.DateTimeFormat('en', { month: 'short', day: 'numeric', year: 'numeric' }).format(new Date(value));
}

export function formatTime(value) {
    if (!value) return '—';
    return new Intl.DateTimeFormat('en', { hour: 'numeric', minute: '2-digit' }).format(new Date(value));
}

export function formatDateTime(value) {
    return value ? `${formatDate(value)} · ${formatTime(value)}` : '—';
}

export function dateTimeInput(value) {
    if (!value) return '';
    const date = new Date(value);
    return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
}

export function dateTimeValue(value) {
    return value ? new Date(value).toISOString() : null;
}
