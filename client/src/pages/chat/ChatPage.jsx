import { Fragment, useEffect, useRef, useState } from 'react';
import { useOutletContext } from 'react-router';
import { useMutation } from '@tanstack/react-query';
import { MessageCircle, Pencil, Send, Trash2 } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth.js';
import { useTeamChat } from '../../hooks/useTeamChat.js';
import { chatService } from '../../services/chatService.js';
import { formatDate, formatTime } from '../../utils/format.js';
import Avatar from '../../components/ui/Avatar.jsx';
import Alert from '../../components/ui/Alert.jsx';
import Button from '../../components/ui/Button.jsx';
import Modal from '../../components/ui/Modal.jsx';
import Field from '../../components/ui/Field.jsx';
import ConfirmDialog from '../../components/ui/ConfirmDialog.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/ui/State.jsx';
import ui from '../../components/ui/ui.module.css';
import styles from './ChatPage.module.css';

function ChatWorkspace({ team }) {
    const { user } = useAuth();
    const { history, messages, mergeMessage, connection, socketError, reconnect } = useTeamChat(team.teamId);
    const [draft, setDraft] = useState('');
    const [editing, setEditing] = useState(null);
    const [editText, setEditText] = useState('');
    const [deleting, setDeleting] = useState(null);
    const scrollRef = useRef(null);
    const atBottom = useRef(true);
    const previousHeight = useRef(null);

    const send = useMutation({
        mutationFn: content => chatService.send(team.teamId, content),
        onSuccess: (message, content) => {
            atBottom.current = true;
            mergeMessage(message);
            setDraft(previous => previous.trim() === content ? '' : previous);
        }
    });
    const edit = useMutation({
        mutationFn: ({ id, content }) => chatService.edit(team.teamId, id, content),
        onSuccess: message => {
            mergeMessage(message);
            setEditing(null);
        }
    });
    const remove = useMutation({
        mutationFn: id => chatService.remove(team.teamId, id),
        onSuccess: () => {
            setDeleting(null);
            return history.refetch();
        }
    });

    useEffect(() => {
        const element = scrollRef.current;
        if (!element || history.isFetchingNextPage) return;
        if (previousHeight.current !== null) {
            element.scrollTop += element.scrollHeight - previousHeight.current;
            previousHeight.current = null;
        } else if (atBottom.current) element.scrollTop = element.scrollHeight;
    }, [messages, history.isFetchingNextPage]);

    function scroll() {
        const element = scrollRef.current;
        atBottom.current = element.scrollHeight - element.scrollTop - element.clientHeight < 100;
    }
    function loadOlder() {
        if (scrollRef.current) previousHeight.current = scrollRef.current.scrollHeight;
        void history.fetchNextPage();
    }
    function submit(event) {
        event.preventDefault();
        if (draft.trim() && !send.isPending) send.mutate(draft.trim());
    }
    function openEdit(message) {
        edit.reset();
        setEditText(message.content);
        setEditing(message);
    }
    function openDelete(message) {
        remove.reset();
        setDeleting(message);
    }

    return (
        <>
            <section className={styles.chat} aria-label="Team chat">
                <header className={styles.header}>
                    <div>
                        <h2>Team chat</h2>
                        <p>{team.name}</p>
                    </div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
                        <span role="status" className={`${styles.connection} ${styles[connection] || ''}`}>
                            <span className={styles.dot} />
                            {connection === 'connected'
                                ? 'Connected'
                                : connection === 'connecting'
                                  ? 'Connecting…'
                                  : 'Offline'}
                        </span>
                        {connection === 'offline' && (
                            <Button variant="secondary" small onClick={reconnect}>
                                Reconnect
                            </Button>
                        )}
                    </div>
                </header>
                <div className={styles.scroll} ref={scrollRef} onScroll={scroll}>
                    {history.hasNextPage && (
                        <Button
                            className={styles.older}
                            variant="secondary"
                            small
                            onClick={loadOlder}
                            busy={history.isFetchingNextPage}
                        >
                            Load older messages
                        </Button>
                    )}
                    {history.isPending ? (
                        <LoadingState text="Loading messages…" />
                    ) : history.isError && !messages.length ? (
                        <ErrorState error={history.error} retry={history.refetch} />
                    ) : messages.length === 0 ? (
                        <EmptyState
                            icon={MessageCircle}
                            title="Start the conversation"
                            description="Send the first message to your team."
                        />
                    ) : (
                        <div className={styles.messages}>
                            {messages.map((message, index) => {
                                const own = message.senderUserId === user.userId;
                                const day = formatDate(message.createdAt);
                                return (
                                    <Fragment key={message.messageId}>
                                        {(index === 0 || formatDate(messages[index - 1].createdAt) !== day) && (
                                            <div className={styles.day}>{day}</div>
                                        )}
                                        <article className={`${styles.message} ${own ? styles.own : ''}`}>
                                            <Avatar
                                                name={message.senderName || 'Team member'}
                                                url={own ? user.avatarUrl : undefined}
                                            />
                                            <div className={styles.messageBody}>
                                                <div className={styles.meta}>
                                                    <strong>{own ? 'You' : message.senderName || 'Team member'}</strong>
                                                    <time dateTime={message.createdAt}>
                                                        {formatTime(message.createdAt)}
                                                    </time>
                                                    {message.editedAt && !message.deletedAt && <span>Edited</span>}
                                                </div>
                                                <div
                                                    className={`${styles.bubble} ${message.deletedAt ? styles.deleted : ''}`}
                                                >
                                                    {message.deletedAt ? 'Message deleted' : message.content}
                                                </div>
                                                {own && !message.deletedAt && (
                                                    <div className={styles.actions}>
                                                        <button type="button" onClick={() => openEdit(message)}>
                                                            <Pencil strokeWidth={1.85} size={13} /> Edit
                                                        </button>
                                                        <button type="button" onClick={() => openDelete(message)}>
                                                            <Trash2 strokeWidth={1.85} size={13} /> Delete
                                                        </button>
                                                    </div>
                                                )}
                                            </div>
                                        </article>
                                    </Fragment>
                                );
                            })}
                        </div>
                    )}
                </div>
                <form className={styles.compose} onSubmit={submit}>
                    <Alert error={send.error || socketError} />
                    <div className={styles.composeRow}>
                        <textarea
                            aria-label="Message"
                            rows={1}
                            placeholder="Write a message…"
                            value={draft}
                            maxLength={4000}
                            onChange={event => setDraft(event.target.value)}
                            onKeyDown={event => {
                                if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
                                    event.preventDefault();
                                    submit(event);
                                }
                            }}
                        />
                        <Button type="submit" busy={send.isPending} disabled={!draft.trim()}>
                            <Send strokeWidth={1.85} size={17} /> Send
                        </Button>
                    </div>
                    <span className={styles.composerHint}>Enter to send · Shift + Enter for a new line</span>
                </form>
            </section>
            {editing && (
                <Modal title="Edit message" onClose={() => setEditing(null)} busy={edit.isPending}>
                    <form
                        className={ui.form}
                        onSubmit={event => {
                            event.preventDefault();
                            if (editText.trim() && !edit.isPending) edit.mutate({ id: editing.messageId, content: editText.trim() });
                        }}
                    >
                        <Alert error={edit.error} />
                        <Field label="Message" htmlFor="edit-message" error={edit.error?.fieldErrors?.content}>
                            <textarea
                                id="edit-message"
                                rows={4}
                                maxLength={4000}
                                value={editText}
                                onChange={event => setEditText(event.target.value)}
                            />
                        </Field>
                        <div className={ui.formActions}>
                            <Button variant="secondary" disabled={edit.isPending} onClick={() => setEditing(null)}>
                                Cancel
                            </Button>
                            <Button type="submit" busy={edit.isPending} disabled={!editText.trim()}>
                                Save message
                            </Button>
                        </div>
                    </form>
                </Modal>
            )}
            {deleting && (
                <ConfirmDialog
                    title="Delete message?"
                    description="The message content will be removed from team chat history."
                    confirmLabel="Delete message"
                    onClose={() => setDeleting(null)}
                    onConfirm={() => remove.mutate(deleting.messageId)}
                    busy={remove.isPending}
                    error={remove.error}
                />
            )}
        </>
    );
}

export default function ChatPage() {
    const { team } = useOutletContext();
    return <ChatWorkspace key={team.teamId} team={team} />;
}
