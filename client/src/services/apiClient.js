const apiUrl = import.meta.env.VITE_API_URL?.replace(/\/$/, '');

let accessToken = null;
let expiresAt = 0;
let refreshPromise = null;
let sessionGeneration = 0;
const sessionListeners = new Set();

export class ApiError extends Error {
    constructor(status, body) {
        super(body?.message || 'The request could not be completed.');
        this.name = 'ApiError';
        this.status = status;
        this.fieldErrors = body?.fieldErrors || {};
    }
}

export function setSession(session) {
    accessToken = session.accessToken;
    expiresAt = Date.now() + session.expiresIn * 1000;
}

export function clearSession() {
    sessionGeneration += 1;
    accessToken = null;
    expiresAt = 0;
    refreshPromise = null;
    sessionListeners.forEach(listener => listener());
}

export function subscribeToSessionEnd(listener) {
    sessionListeners.add(listener);
    return () => sessionListeners.delete(listener);
}

export function getTokenExpiry() {
    return expiresAt;
}

export function queryString(params = {}) {
    const query = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
        if (value !== '' && value !== null && value !== undefined) {
            query.set(key, String(value));
        }
    });
    const result = query.toString();
    return result ? `?${result}` : '';
}

function resolveUrl(path) {
    if (!apiUrl) throw new Error('VITE_API_URL is not configured.');
    if (!path.startsWith('/') || path.startsWith('//')) throw new Error('Invalid API path.');
    const relative = path.startsWith('/api/v1/') ? path.slice('/api/v1'.length) : path;
    return `${apiUrl}${relative}`;
}

async function sendRequest(path, { method = 'GET', body, token, csrfToken, responseType, signal } = {}) {
    const headers = new Headers();
    if (token) headers.set('Authorization', `Bearer ${token}`);
    if (csrfToken) headers.set('X-XSRF-TOKEN', csrfToken);

    let payload = body;
    if (body !== undefined && !(body instanceof FormData)) {
        headers.set('Content-Type', 'application/json');
        payload = JSON.stringify(body);
    }

    const response = await fetch(resolveUrl(path), {
        method,
        headers,
        body: payload,
        credentials: 'include',
        signal
    });

    if (!response.ok) {
        const error = await response.json().catch(() => null);
        throw new ApiError(response.status, error);
    }

    if (response.status === 204 || response.headers.get('content-length') === '0') return null;
    if (responseType === 'blob') return response.blob();
    const text = await response.text();
    return text ? JSON.parse(text) : null;
}

export async function csrfRequest(path, options = {}) {
    const { token } = await sendRequest('/auth/csrf');
    return sendRequest(path, { ...options, csrfToken: token });
}

export function refreshSession() {
    if (!refreshPromise) {
        const generation = sessionGeneration;
        const pending = csrfRequest('/auth/refresh', { method: 'POST' })
            .then(session => {
                if (generation !== sessionGeneration) throw new ApiError(401);
                setSession(session);
                return session.accessToken;
            })
            .catch(error => {
                if (generation === sessionGeneration && (error.status === 401 || error.status === 403)) clearSession();
                throw error;
            })
            .finally(() => {
                if (refreshPromise === pending) refreshPromise = null;
            });
        refreshPromise = pending;
    }
    return refreshPromise;
}

export function validAccessToken() {
    if (accessToken && expiresAt > Date.now() + 10000) return Promise.resolve(accessToken);
    return refreshSession();
}

export async function logoutSession() {
    if (refreshPromise) await refreshPromise.catch(() => null);
    await csrfRequest('/auth/logout', { method: 'POST' });
    clearSession();
}

export async function apiRequest(path, options = {}) {
    if (options.public) return sendRequest(path, options);

    const token = await validAccessToken();
    try {
        return await sendRequest(path, { ...options, token });
    } catch (error) {
        if (error.status !== 401) throw error;
        const refreshedToken = accessToken && accessToken !== token ? accessToken : await refreshSession();
        try {
            return await sendRequest(path, { ...options, token: refreshedToken });
        } catch (retryError) {
            if (retryError.status === 401 && accessToken === refreshedToken) clearSession();
            throw retryError;
        }
    }
}
