import { useEffect } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Client } from '@stomp/stompjs';
import { getTokenExpiry, validAccessToken } from '../services/apiClient.js';

export function useInvitationUpdates(userId) {
    const queryClient = useQueryClient();
    useEffect(() => {
        if (!userId || !import.meta.env.VITE_WS_URL) return;
        let active = true;
        let renewalTimer;
        const refresh = () => {
            if (!active) return;
            void queryClient.invalidateQueries({ queryKey: ['invitations'] });
            void queryClient.invalidateQueries({ queryKey: ['teams'] });
            void queryClient.invalidateQueries({ queryKey: ['members'] });
        };
        const client = new Client({ brokerURL: import.meta.env.VITE_WS_URL, reconnectDelay: 3000, connectionTimeout: 8000 });
        client.beforeConnect = async () => {
            try {
                const token = await validAccessToken();
                if (active) client.connectHeaders = { Authorization: `Bearer ${token}` };
            } catch {
                void client.deactivate();
            }
        };
        client.onConnect = () => {
            if (!active) return;
            client.subscribe('/user/queue/invitations', refresh);
            refresh(); // catch up on changes while disconnected
            clearTimeout(renewalTimer);
            renewalTimer = setTimeout(async () => {
                if (!active) return;
                await client.deactivate();
                if (active) client.activate();
            }, Math.max(1000, getTokenExpiry() - Date.now() - 8000));
        };
        client.onWebSocketClose = () => clearTimeout(renewalTimer);
        const reconnect = () => { if (active && !client.active) client.activate(); };
        window.addEventListener('online', reconnect);
        window.addEventListener('focus', reconnect);
        client.activate();
        return () => {
            active = false;
            clearTimeout(renewalTimer);
            window.removeEventListener('online', reconnect);
            window.removeEventListener('focus', reconnect);
            void client.deactivate();
        };
    }, [queryClient, userId]);
}
