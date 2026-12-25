import { useCallback, useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { AuthContext } from './authContext.js';
import { authService } from '../services/authService.js';
import { profileService } from '../services/profileService.js';
import { subscribeToSessionEnd } from '../services/apiClient.js';

export default function AuthProvider({ children }) {
    const queryClient = useQueryClient();
    const [user, setUser] = useState(null);
    const [loading, setLoading] = useState(true);
    const [connectionError, setConnectionError] = useState(false);

    useEffect(
        () =>
            subscribeToSessionEnd(() => {
                setUser(null);
                queryClient.clear();
            }),
        [queryClient]
    );

    useEffect(() => {
        let active = true;
        async function restore() {
            try {
                await authService.restore();
                const profile = await profileService.get();
                if (active) setUser(profile);
            } catch (error) {
                if (active && error.status !== 401 && error.status !== 403) setConnectionError(true);
            } finally {
                if (active) setLoading(false);
            }
        }
        void restore();
        return () => {
            active = false;
        };
    }, []);

    const login = useCallback(
        async credentials => {
            queryClient.clear();
            await authService.login(credentials);
            const profile = await profileService.get();
            setUser(profile);
            setConnectionError(false);
            return profile;
        },
        [queryClient]
    );

    const logout = useCallback(async () => {
        await authService.logout();
        setUser(null);
    }, []);

    const refreshProfile = useCallback(async () => {
        const profile = await profileService.get();
        setUser(profile);
        return profile;
    }, []);

    return (
        <AuthContext.Provider value={{ user, loading, connectionError, login, logout, refreshProfile }}>
            {children}
        </AuthContext.Provider>
    );
}
