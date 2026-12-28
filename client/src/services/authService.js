import { apiRequest, csrfRequest, logoutSession, refreshSession, setSession } from './apiClient.js';

export const authService = {
    register: body => apiRequest('/auth/register', { method: 'POST', body, public: true }),
    verifyEmail: body => apiRequest('/auth/verify-email', { method: 'POST', body, public: true }),
    resendCode: email => apiRequest('/auth/resend-code', { method: 'POST', body: { email }, public: true }),
    async login(body) {
        const session = await csrfRequest('/auth/login', { method: 'POST', body });
        setSession(session);
        return session;
    },
    restore: refreshSession,
    logout: logoutSession,
    forgotPassword: email => apiRequest('/auth/forgot-password', { method: 'POST', body: { email }, public: true }),
    resetPassword: body => apiRequest('/auth/reset-password', { method: 'POST', body, public: true })
};
