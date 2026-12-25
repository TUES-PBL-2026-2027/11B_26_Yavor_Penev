import { useCallback, useEffect, useMemo, useState } from 'react';
import { useInfiniteQuery, useQueryClient } from '@tanstack/react-query';
import { Client } from '@stomp/stompjs';
import { chatService } from '../services/chatService.js';
import { getTokenExpiry, validAccessToken } from '../services/apiClient.js';

function normalizedInstant(value) {
    return value.replace(/(?:\.(\d+))?Z$/, (_, fraction = '') => `.${fraction.padEnd(9, '0')}Z`);
}

function revision(message) {
    return normalizedInstant(message.deletedAt || message.editedAt || message.createdAt);
}

export function useTeamChat(teamId) {
    const queryClient = useQueryClient();
    const [events, setEvents] = useState(() => new Map());
    const [connection, setConnection] = useState('connecting');
    const [socketError, setSocketError] = useState(null);
    const [connectionAttempt, setConnectionAttempt] = useState(0);

    const history = useInfiniteQuery({
        queryKey: ['chat', teamId],
        initialPageParam: null,
        queryFn: ({ pageParam, signal }) => chatService.history(teamId, pageParam, signal),
        getNextPageParam: last => (last.hasMore ? last.nextBefore : undefined),
        refetchOnWindowFocus: false
    });

    const mergeMessage = useCallback(
        message => {
            if (!message || message.teamId !== teamId) return;
            setEvents(previous => {
                const saved = previous.get(message.messageId);
                if (saved && revision(saved) >= revision(message)) return previous;
                const next = new Map(previous);
                next.set(message.messageId, message);
                return next;
            });
        },
        [teamId]
    );

    useEffect(() => {
        let active = true;
        let renewalTimer;
        const client = new Client({
            brokerURL: import.meta.env.VITE_WS_URL,
            reconnectDelay: 3000,
            connectionTimeout: 8000
        });

        client.beforeConnect = async () => {
            try {
                const token = await validAccessToken();
                if (!active) return;
                client.connectHeaders = { Authorization: `Bearer ${token}` };
            } catch (error) {
                if (active) {
                    setConnection('offline');
                    setSocketError(error);
                }
                void client.deactivate();
            }
        };

        client.onConnect = () => {
            if (!active) return;
            setConnection('connected');
            setSocketError(null);
            client.subscribe(`/topic/teams/${teamId}/chat`, frame => {
                if (!active) return;
                try {
                    mergeMessage(JSON.parse(frame.body).message);
                } catch {
                    setSocketError(new Error('A chat update could not be read.'));
                }
            });
            client.subscribe('/user/queue/chat-errors', frame => {
                if (!active) return;
                try {
                    setSocketError(new Error(JSON.parse(frame.body).message));
                } catch {
                    setSocketError(new Error('A chat request failed.'));
                }
            });

            queryClient.invalidateQueries({ queryKey: ['chat', teamId] });
            clearTimeout(renewalTimer);
            // Reconnect before the authenticated WebSocket token expires.
            renewalTimer = setTimeout(
                async () => {
                    if (!active) return;
                    setConnection('connecting');
                    await client.deactivate();
                    if (active) client.activate();
                },
                Math.max(1000, getTokenExpiry() - Date.now() - 8000)
            );
        };

        client.onStompError = frame => {
            if (active) {
                setConnection('offline');
                setSocketError(new Error(frame.headers.message || 'Chat access denied.'));
            }
            void client.deactivate();
        };
        client.onWebSocketClose = () => {
            clearTimeout(renewalTimer);
            if (active && client.active) setConnection('connecting');
        };
        client.onWebSocketError = () => {
            if (active) setConnection('connecting');
        };
        client.activate();

        return () => {
            active = false;
            clearTimeout(renewalTimer);
            void client.deactivate();
        };
    }, [teamId, mergeMessage, queryClient, connectionAttempt]);

    const messages = useMemo(() => {
        const map = new Map();
        for (const page of history.data?.pages || [])
            for (const message of page.messages) map.set(message.messageId, message);
        for (const [id, message] of events) {
            const saved = map.get(id);
            if (!saved || revision(message) > revision(saved)) map.set(id, message);
        }
        return Array.from(map.values()).sort(
            (a, b) => normalizedInstant(a.createdAt).localeCompare(normalizedInstant(b.createdAt)) || a.messageId.localeCompare(b.messageId)
        );
    }, [history.data, events]);

    function reconnect() {
        setConnection('connecting');
        setSocketError(null);
        setConnectionAttempt(value => value + 1);
    }

    return { history, messages, mergeMessage, connection, socketError, reconnect };
}
