import { lazy } from 'react';
import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router';
import { useAuth } from '../hooks/useAuth.js';
import ToastProvider from '../context/ToastProvider.jsx';
import AppLayout from '../layouts/AppLayout.jsx';
import AuthLayout from '../layouts/AuthLayout.jsx';
import TeamLayout from '../layouts/TeamLayout.jsx';
import AdminLayout from '../layouts/AdminLayout.jsx';
import DashboardPage from '../pages/DashboardPage.jsx';
import LoginPage from '../pages/auth/LoginPage.jsx';
import { LoadingState } from '../components/ui/State.jsx';
import { isAdmin } from '../utils/permissions.js';

const RegisterPage = lazy(() => import('../pages/auth/RegisterPage.jsx'));
const VerifyEmailPage = lazy(() => import('../pages/auth/VerifyEmailPage.jsx'));
const ForgotPasswordPage = lazy(() => import('../pages/auth/ForgotPasswordPage.jsx'));
const ResetPasswordPage = lazy(() => import('../pages/auth/ResetPasswordPage.jsx'));
const ProfilePage = lazy(() => import('../pages/profile/ProfilePage.jsx'));
const TeamsPage = lazy(() => import('../pages/team/TeamsPage.jsx'));
const TeamOverviewPage = lazy(() => import('../pages/team/TeamOverviewPage.jsx'));
const TeamSettingsPage = lazy(() => import('../pages/team/TeamSettingsPage.jsx'));
const TeamMembersPage = lazy(() => import('../pages/team/TeamMembersPage.jsx'));
const TeamInvitationsPage = lazy(() => import('../pages/team/TeamInvitationsPage.jsx'));
const InvitationsPage = lazy(() => import('../pages/team/InvitationsPage.jsx'));
const PersonalTasksPage = lazy(() => import('../pages/task/TaskListPage.jsx').then(module => ({ default: module.PersonalTasksPage })));
const TeamTasksPage = lazy(() => import('../pages/task/TaskListPage.jsx').then(module => ({ default: module.TeamTasksPage })));
const KanbanPage = lazy(() => import('../pages/task/KanbanPage.jsx'));
const ChatPage = lazy(() => import('../pages/chat/ChatPage.jsx'));
const AdminOverviewPage = lazy(() => import('../pages/admin/AdminOverviewPage.jsx'));
const AdminUsersPage = lazy(() => import('../pages/admin/AdminUsersPage.jsx'));

function RequireAuth() {
    const { user, loading } = useAuth();
    const location = useLocation();
    if (loading) return <LoadingState text="Opening your workspace…" />;
    return user ? (
        <Outlet />
    ) : (
        <Navigate to="/login" state={{ returnTo: location.pathname + location.search }} replace />
    );
}

function GuestOnly() {
    const { user, loading } = useAuth();
    const location = useLocation();
    if (loading) return <LoadingState text="Opening TMS…" />;
    return user ? <Navigate to={location.state?.returnTo || '/'} replace /> : <Outlet />;
}

function RequireAdmin() {
    const { user } = useAuth();
    return isAdmin(user?.systemRole) ? <Outlet /> : <Navigate to="/" replace />;
}

function AppRoutes() {
    return (
        <Routes>
            <Route element={<GuestOnly />}>
                <Route element={<AuthLayout />}>
                    <Route path="/login" element={<LoginPage />} />
                    <Route path="/register" element={<RegisterPage />} />
                    <Route path="/verify-email" element={<VerifyEmailPage />} />
                    <Route path="/forgot-password" element={<ForgotPasswordPage />} />
                    <Route path="/reset-password" element={<ResetPasswordPage />} />
                </Route>
            </Route>
            <Route element={<RequireAuth />}>
                <Route element={<ToastProvider><AppLayout /></ToastProvider>}>
                    <Route index element={<DashboardPage />} />
                    <Route path="/teams" element={<TeamsPage />} />
                    <Route path="/teams/:teamId" element={<TeamLayout />}>
                        <Route index element={<TeamOverviewPage />} />
                        <Route path="tasks" element={<TeamTasksPage />} />
                        <Route path="kanban" element={<KanbanPage />} />
                        <Route path="members" element={<TeamMembersPage />} />
                        <Route path="chat" element={<ChatPage />} />
                        <Route path="invitations" element={<TeamInvitationsPage />} />
                        <Route path="settings" element={<TeamSettingsPage />} />
                    </Route>
                    <Route path="/tasks" element={<PersonalTasksPage />} />
                    <Route path="/invitations" element={<InvitationsPage />} />
                    <Route path="/profile" element={<ProfilePage />} />
                    <Route element={<RequireAdmin />}>
                        <Route path="/admin" element={<AdminLayout />}>
                            <Route index element={<AdminOverviewPage />} />
                            <Route path="users" element={<AdminUsersPage />} />
                        </Route>
                    </Route>
                </Route>
            </Route>
            <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
    );
}

export default AppRoutes;
