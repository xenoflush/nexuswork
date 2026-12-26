import React, { useEffect, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  Activity,
  Bell,
  BookOpen,
  CalendarRange,
  CheckCheck,
  CheckSquare,
  GitBranch,
  Kanban,
  KeyRound,
  Layers,
  LayoutDashboard,
  ListFilter,
  ListTodo,
  LogOut,
  Menu,
  Plus,
  Search,
  Trash2,
  UserPlus,
  X,
} from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import { extractErrorMessage } from '../api/client';
import { ActivityFeedPanel } from '../components/ActivityFeedPanel';
import { CommandPaletteModal } from '../components/CommandPaletteModal';
import { KnowledgeWikiView } from '../components/KnowledgeWikiView';
import { DashboardView } from '../components/DashboardView';
import { GithubIntegrationPanel } from '../components/GithubIntegrationPanel';
import { IssueDetailDrawer } from '../components/IssueDetailDrawer';
import { IssueExplorerView } from '../components/IssueExplorerView';
import { WorkBoardView } from '../components/WorkBoardView';
import { MyTasksView } from '../components/MyTasksView';
import { WbsGanttView } from '../components/WbsGanttView';
import type {
  ActivityLog,
  IssuePriority,
  IssueType,
  NotificationItem,
  UserProfile,
  WorkspaceRole,
} from '../types/nexus';

type ActiveTab =
  | 'dashboard'
  | 'board'
  | 'explorer'
  | 'backlog'
  | 'gantt'
  | 'my-tasks'
  | 'wiki'
  | 'github'
  | 'activity';

interface WorkspaceShellProps {
  user: UserProfile;
  onLogout: () => void;
}

export const WorkspaceShell: React.FC<WorkspaceShellProps> = ({ user, onLogout }) => {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState<ActiveTab>('dashboard');
  const [selectedWorkspaceId, setSelectedWorkspaceId] = useState<number | null>(null);
  const [selectedProjectId, setSelectedProjectId] = useState<number | null>(null);
  const [analyticsProjectId, setAnalyticsProjectId] = useState<number | null>(null);
  const [explorerPreset, setExplorerPreset] = useState<'ALL' | 'ASSIGNED' | 'WATCHING'>('ALL');
  const [selectedSpaceId, setSelectedSpaceId] = useState<number | null>(null);
  const [selectedPageId, setSelectedPageId] = useState<number | null>(null);
  const [drawerIssueKey, setDrawerIssueKey] = useState<string | null>(null);
  const [searchOpen, setSearchOpen] = useState(false);
  const [mobileNavOpen, setMobileNavOpen] = useState(false);

  const [showNewWorkspace, setShowNewWorkspace] = useState(false);
  const [newWorkspaceName, setNewWorkspaceName] = useState('');
  const [newWorkspaceSlug, setNewWorkspaceSlug] = useState('');
  const [newWorkspaceDesc, setNewWorkspaceDesc] = useState('');
  const [workspaceFormError, setWorkspaceFormError] = useState<string | null>(null);
  const [creatingWorkspace, setCreatingWorkspace] = useState(false);

  const [showNewProject, setShowNewProject] = useState(false);
  const [newProjectKey, setNewProjectKey] = useState('');
  const [newProjectName, setNewProjectName] = useState('');
  const [projectFormError, setProjectFormError] = useState<string | null>(null);

  const [inviteEmail, setInviteEmail] = useState('');
  const [inviteRole, setInviteRole] = useState<WorkspaceRole>('MEMBER');
  const [showInvite, setShowInvite] = useState(false);
  const [inviteFormError, setInviteFormError] = useState<string | null>(null);
  const [showNotifications, setShowNotifications] = useState(false);

  const [showPasswordModal, setShowPasswordModal] = useState(false);
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [passwordFormError, setPasswordFormError] = useState<string | null>(null);
  const [passwordUpdating, setPasswordUpdating] = useState(false);

  const [showCreateIssueModal, setShowCreateIssueModal] = useState(false);
  const [createProjId, setCreateProjId] = useState<number>(0);
  const [createType, setCreateType] = useState<IssueType>('TASK');
  const [createPriority, setCreatePriority] = useState<IssuePriority>('MEDIUM');
  const [createTitle, setCreateTitle] = useState('');
  const [createDesc, setCreateDesc] = useState('');
  const [createAssigneeId, setCreateAssigneeId] = useState<string>('');
  const [createError, setCreateError] = useState<string | null>(null);

  const [commentNotice, setCommentNotice] = useState<{
    issueKey: string;
    actorName: string;
    preview: string;
  } | null>(null);

  const workspacesQuery = useQuery({
    queryKey: ['workspaces'],
    queryFn: nexusApi.listWorkspaces,
  });

  useEffect(() => {
    const list = workspacesQuery.data ?? [];
    if (list.length > 0 && !selectedWorkspaceId) {
      setSelectedWorkspaceId(list[0].id);
    }
  }, [workspacesQuery.data, selectedWorkspaceId]);

  const workspaceId = selectedWorkspaceId ?? 0;

  const projectsQuery = useQuery({
    queryKey: ['projects', workspaceId],
    queryFn: () => nexusApi.listProjects(workspaceId),
    enabled: workspaceId > 0,
  });

  const spacesQuery = useQuery({
    queryKey: ['spaces', workspaceId],
    queryFn: () => nexusApi.listSpaces(workspaceId),
    enabled: workspaceId > 0,
  });

  const membersQuery = useQuery({
    queryKey: ['members', workspaceId],
    queryFn: () => nexusApi.listMembers(workspaceId),
    enabled: workspaceId > 0,
  });

  const activitiesQuery = useQuery({
    queryKey: ['activities', workspaceId],
    queryFn: () => nexusApi.listActivities(workspaceId),
    enabled: workspaceId > 0,
  });

  const myTasksQuery = useQuery({
    queryKey: ['myTasks', workspaceId],
    queryFn: () => nexusApi.getMyTasks(workspaceId),
    enabled: workspaceId > 0,
  });

  const githubIntegrationsQuery = useQuery({
    queryKey: ['githubIntegrations', workspaceId],
    queryFn: () => nexusApi.listGithubIntegrations(workspaceId),
    enabled: workspaceId > 0,
  });

  const githubBindingsQuery = useQuery({
    queryKey: ['githubBindings', workspaceId],
    queryFn: () => nexusApi.listGithubBindings(workspaceId),
    enabled: workspaceId > 0,
  });

  const dashboardQuery = useQuery({
    queryKey: ['dashboard', workspaceId, analyticsProjectId],
    queryFn: () => nexusApi.getDashboard(workspaceId, analyticsProjectId),
    enabled: workspaceId > 0,
  });

  const wbsGanttQuery = useQuery({
    queryKey: ['wbsGantt', workspaceId, analyticsProjectId],
    queryFn: () => nexusApi.getWbsGantt(workspaceId, analyticsProjectId),
    enabled: workspaceId > 0,
  });

  const notificationsQuery = useQuery({
    queryKey: ['notifications', workspaceId],
    queryFn: () => nexusApi.listNotifications(workspaceId),
    enabled: workspaceId > 0,
  });

  useEffect(() => {
    const list = projectsQuery.data ?? [];
    if (list.length > 0 && (!selectedProjectId || !list.some((p) => p.id === selectedProjectId))) {
      setSelectedProjectId(list[0].id);
    }
    if (list.length > 0 && (!createProjId || !list.some((p) => p.id === createProjId))) {
      setCreateProjId(list[0].id);
    }
  }, [projectsQuery.data, selectedProjectId, createProjId]);

  useEffect(() => {
    const list = spacesQuery.data ?? [];
    if (list.length > 0 && (!selectedSpaceId || !list.some((s) => s.id === selectedSpaceId))) {
      setSelectedSpaceId(list[0].id);
    }
  }, [spacesQuery.data, selectedSpaceId]);

  const projectId = selectedProjectId ?? 0;

  const sprintsQuery = useQuery({
    queryKey: ['sprints', workspaceId, projectId],
    queryFn: () => nexusApi.listSprints(workspaceId, projectId),
    enabled: workspaceId > 0 && projectId > 0,
  });

  const issuesQuery = useQuery({
    queryKey: ['issues', workspaceId, projectId],
    queryFn: () => nexusApi.listIssues(workspaceId, projectId),
    enabled: workspaceId > 0 && projectId > 0,
  });

  const taskOverviewsQuery = useQuery({
    queryKey: ['taskOverviews', workspaceId, projectId],
    queryFn: () => nexusApi.getProjectTaskOverviews(workspaceId, projectId),
    enabled: workspaceId > 0 && projectId > 0,
  });

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setSearchOpen((prev) => !prev);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  useEffect(() => {
    if (!workspaceId) {
      return;
    }
    return nexusApi.subscribeEvents(workspaceId, (eventName, payload) => {
      if (eventName === 'activity') {
        queryClient.setQueryData<ActivityLog[]>(['activities', workspaceId], (old) => {
          const item = payload as ActivityLog;
          const prev = old ?? [];
          if (prev.some((x) => x.id === item.id)) {
            return prev;
          }
          return [item, ...prev].slice(0, 40);
        });
      } else if (eventName === 'comment-notification') {
        const notice = payload as {
          issueKey?: string;
          actorName?: string;
          preview?: string;
          recipientUserIds?: number[];
        };
        if (
          notice.issueKey &&
          notice.actorName &&
          Array.isArray(notice.recipientUserIds) &&
          notice.recipientUserIds.includes(user.id)
        ) {
          setCommentNotice({
            issueKey: notice.issueKey,
            actorName: notice.actorName,
            preview: notice.preview ?? '',
          });
          void queryClient.invalidateQueries({ queryKey: ['notifications', workspaceId] });
        }
      }
    });
  }, [workspaceId, queryClient, user.id]);

  const refreshProjectData = () => {
    void queryClient.invalidateQueries({ queryKey: ['projects', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['sprints', workspaceId, projectId] });
    void queryClient.invalidateQueries({ queryKey: ['issues', workspaceId, projectId] });
    void queryClient.invalidateQueries({ queryKey: ['taskOverviews', workspaceId, projectId] });
    void queryClient.invalidateQueries({ queryKey: ['myTasks', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['spaces', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['activities', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['githubIntegrations', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['githubBindings', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['dashboard', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['wbsGantt', workspaceId] });
    void queryClient.invalidateQueries({ queryKey: ['notifications', workspaceId] });
  };

  const handleOpenNotification = async (notif: NotificationItem) => {
    if (!notif.read) {
      await nexusApi.markNotificationRead(workspaceId, notif.id);
      void queryClient.invalidateQueries({ queryKey: ['notifications', workspaceId] });
    }
    setShowNotifications(false);
    setDrawerIssueKey(notif.issueKey);
  };

  const handleCreateWorkspace = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmedName = newWorkspaceName.trim();
    const normalizedSlug = newWorkspaceSlug.trim().toLowerCase();
    if (!trimmedName || !normalizedSlug) {
      return;
    }
    try {
      setCreatingWorkspace(true);
      setWorkspaceFormError(null);
      const created = await nexusApi.createWorkspace({
        name: trimmedName,
        slug: normalizedSlug,
        description: newWorkspaceDesc.trim() || undefined,
      });
      await queryClient.invalidateQueries({ queryKey: ['workspaces'] });
      setSelectedWorkspaceId(created.id);
      setSelectedProjectId(null);
      setAnalyticsProjectId(null);
      setSelectedSpaceId(null);
      setSelectedPageId(null);
      setNewWorkspaceName('');
      setNewWorkspaceSlug('');
      setNewWorkspaceDesc('');
      setShowNewWorkspace(false);
    } catch (err) {
      setWorkspaceFormError(extractErrorMessage(err));
    } finally {
      setCreatingWorkspace(false);
    }
  };

  const handleGlobalCreateIssue = async (e: React.FormEvent) => {
    e.preventDefault();
    const targetProjectId = createProjId || selectedProjectId || projectsQuery.data?.[0]?.id;
    if (!targetProjectId || !createTitle.trim()) {
      return;
    }
    try {
      setCreateError(null);
      const created = await nexusApi.createIssue(workspaceId, targetProjectId, {
        title: createTitle.trim(),
        descriptionText: createDesc.trim() || undefined,
        issueType: createType,
        priority: createPriority,
        assigneeId: createAssigneeId ? Number(createAssigneeId) : null,
      });
      setCreateTitle('');
      setCreateDesc('');
      setCreateAssigneeId('');
      setShowCreateIssueModal(false);
      refreshProjectData();
      setDrawerIssueKey(created.issueKey);
    } catch (err) {
      setCreateError(extractErrorMessage(err));
    }
  };

  const currentProject = (projectsQuery.data ?? []).find((p) => p.id === selectedProjectId) ?? null;
  const unreadNotifCount = notificationsQuery.data?.unreadCount ?? 0;
  const notificationsList = notificationsQuery.data?.notifications ?? [];
  const activeIssueCreatedAt =
    dashboardQuery.data?.allIssues.find((x) => x.issueKey === drawerIssueKey)?.createdAt ?? null;

  type NavEntry = {
    key: ActiveTab;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
    badge: number | null;
  };

  const navGroups: Array<{ section: string; items: NavEntry[] }> = [
    {
      section: '작업 트래커',
      items: [
        { key: 'dashboard', label: '대시보드', icon: LayoutDashboard, badge: null },
        { key: 'board', label: '작업 보드', icon: Kanban, badge: null },
        { key: 'explorer', label: '작업 탐색기', icon: ListFilter, badge: null },
        { key: 'backlog', label: '백로그', icon: ListTodo, badge: null },
        { key: 'gantt', label: 'WBS Gantt', icon: CalendarRange, badge: null },
        { key: 'my-tasks', label: '내 작업', icon: CheckSquare, badge: (myTasksQuery.data ?? []).length },
      ],
    },
    {
      section: '지식 · 개발',
      items: [
        { key: 'wiki', label: '지식 베이스', icon: BookOpen, badge: null },
        { key: 'github', label: 'GitHub 연동', icon: GitBranch, badge: null },
        { key: 'activity', label: '활동 타임라인', icon: Activity, badge: null },
      ],
    },
  ];

  const activeNavTitle =
    navGroups.flatMap((g) => g.items).find((item) => item.key === activeTab)?.label ?? '대시보드';

  const renderSidebarContent = () => (
    <div className="flex flex-col h-full">
      <div className="px-4 py-4 border-b border-slate-800/80 flex items-center justify-between">
        <button
          type="button"
          onClick={() => {
            setActiveTab('dashboard');
            setMobileNavOpen(false);
          }}
          className="flex items-center gap-2.5 text-left hover:opacity-90"
        >
          <span className="w-8 h-8 rounded-xl bg-gradient-to-br from-indigo-500 to-violet-600 text-white flex items-center justify-center shadow-md shadow-indigo-500/30">
            <Layers className="w-4 h-4" />
          </span>
          <div>
            <div className="text-sm font-extrabold tracking-tight text-white">NexusWork</div>
            <div className="text-[10px] font-medium text-indigo-300/80 tracking-wider uppercase">
              Work & Knowledge
            </div>
          </div>
        </button>
        <button
          type="button"
          onClick={() => setMobileNavOpen(false)}
          className="lg:hidden p-1 rounded text-slate-400 hover:text-white"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      <div className="p-3 border-b border-slate-800/80 space-y-1.5">
        <div className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 px-1">
          워크스페이스
        </div>
        <div className="flex items-center gap-1.5">
          <select
            value={selectedWorkspaceId ?? ''}
            onChange={(e) => {
              setSelectedWorkspaceId(Number(e.target.value));
              setSelectedProjectId(null);
              setAnalyticsProjectId(null);
              setSelectedSpaceId(null);
              setSelectedPageId(null);
            }}
            className="flex-1 min-w-0 text-xs font-semibold border border-slate-700 rounded-lg px-2.5 py-1.5 bg-slate-900 text-slate-100 outline-none focus:border-indigo-500"
          >
            {(workspacesQuery.data ?? []).length === 0 ? (
              <option value="">워크스페이스 없음</option>
            ) : (
              (workspacesQuery.data ?? []).map((ws) => (
                <option key={ws.id} value={ws.id}>
                  {ws.name} ({ws.myRole})
                </option>
              ))
            )}
          </select>
          <button
            type="button"
            onClick={() => {
              setWorkspaceFormError(null);
              setShowNewWorkspace((prev) => !prev);
            }}
            className="p-1.5 rounded-lg bg-slate-800 hover:bg-indigo-600 text-slate-200 hover:text-white transition"
            title="새 워크스페이스 만들기"
          >
            <Plus className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      <nav className="flex-1 overflow-y-auto p-3 space-y-5">
        {navGroups.map((group) => (
          <div key={group.section} className="space-y-1">
            <div className="px-2.5 text-[10px] font-semibold uppercase tracking-wider text-slate-500">
              {group.section}
            </div>
            <div className="space-y-0.5">
              {group.items.map(({ key: tabKey, label, icon: IconComp, badge: badgeCount }) => {
                const isActive = activeTab === tabKey;
                return (
                  <button
                    key={tabKey}
                    type="button"
                    onClick={() => {
                      setActiveTab(tabKey);
                      setMobileNavOpen(false);
                    }}
                    className={`w-full px-3 py-2 rounded-xl flex items-center justify-between text-xs font-medium transition ${
                      isActive
                        ? 'bg-indigo-600/20 text-indigo-200 border border-indigo-500/35 font-semibold shadow-sm'
                        : 'text-slate-400 hover:bg-slate-900 hover:text-slate-100 border border-transparent'
                    }`}
                  >
                    <span className="flex items-center gap-2.5">
                      <IconComp className={`w-4 h-4 ${isActive ? 'text-indigo-400' : 'text-slate-500'}`} />
                      {label}
                    </span>
                    {badgeCount !== null && (
                      <span
                        className={`px-1.5 py-0.5 rounded-full text-[10px] font-bold ${
                          isActive ? 'bg-indigo-500 text-white' : 'bg-slate-800 text-slate-300'
                        }`}
                      >
                        {badgeCount}
                      </span>
                    )}
                  </button>
                );
              })}
            </div>
          </div>
        ))}
      </nav>

      <div className="p-3 border-t border-slate-800/80 flex items-center justify-between gap-2 bg-slate-900/50">
        <div className="flex items-center gap-2.5 min-w-0">
          <span
            className="w-8 h-8 rounded-full text-white text-xs font-bold flex items-center justify-center shrink-0 ring-2 ring-slate-700"
            style={{ backgroundColor: user.avatarColor }}
            title={user.email}
          >
            {user.displayName.slice(0, 1)}
          </span>
          <div className="min-w-0">
            <div className="text-xs font-semibold text-white truncate">{user.displayName}</div>
            <div className="text-[10px] text-slate-400 truncate">{user.email}</div>
          </div>
        </div>
        <div className="flex items-center gap-1 shrink-0">
          <button
            type="button"
            onClick={() => {
              setPasswordFormError(null);
              setCurrentPassword('');
              setNewPassword('');
              setShowPasswordModal(true);
            }}
            className="p-1.5 rounded-lg text-slate-400 hover:text-indigo-300 hover:bg-slate-800 transition"
            title="비밀번호 변경"
          >
            <KeyRound className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={onLogout}
            className="p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800 transition"
            title="로그아웃"
          >
            <LogOut className="w-4 h-4" />
          </button>
        </div>
      </div>
    </div>
  );

  return (
    <div className="min-h-screen flex bg-[#F4F5FA]">
      <aside className="hidden lg:flex w-60 shrink-0 flex-col bg-slate-950 border-r border-slate-800/90 sticky top-0 h-screen">
        {renderSidebarContent()}
      </aside>

      {mobileNavOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div
            className="fixed inset-0 bg-slate-950/70 backdrop-blur-sm"
            onClick={() => setMobileNavOpen(false)}
          />
          <aside className="relative z-10 w-64 max-w-[80vw] bg-slate-950 border-r border-slate-800 h-full flex flex-col shadow-2xl">
            {renderSidebarContent()}
          </aside>
        </div>
      )}

      <div className="flex-1 min-w-0 flex flex-col">
        <header className="sticky top-0 z-30 bg-slate-900/95 backdrop-blur border-b border-slate-800 text-slate-100 shadow-sm px-4 lg:px-6 py-2.5 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-3 flex-wrap">
            <button
              type="button"
              onClick={() => setMobileNavOpen(true)}
              className="lg:hidden p-1.5 rounded-lg bg-slate-800 text-slate-200 hover:bg-slate-700"
              title="메뉴 열기"
            >
              <Menu className="w-4 h-4" />
            </button>
            <div className="flex items-center gap-2">
              <span className="text-sm font-bold text-white tracking-tight">{activeNavTitle}</span>
              {currentProject && (activeTab === 'board' || activeTab === 'backlog') && (
                <span className="hidden sm:inline-flex px-2 py-0.5 rounded-full bg-indigo-500/20 border border-indigo-400/30 text-[11px] font-mono text-indigo-200">
                  {currentProject.projectKey}
                </span>
              )}
            </div>

            {workspaceId > 0 && (
              <button
                type="button"
                onClick={() => {
                  setCreateProjId(selectedProjectId || projectsQuery.data?.[0]?.id || 0);
                  setCreateError(null);
                  setShowCreateIssueModal(true);
                }}
                className="px-3 py-1.5 rounded-lg bg-gradient-to-r from-indigo-500 to-violet-600 hover:from-indigo-600 hover:to-violet-700 text-white text-xs font-semibold flex items-center gap-1 shadow-sm shadow-indigo-500/25 transition"
              >
                <Plus className="w-3.5 h-3.5" />
                새 작업
              </button>
            )}
          </div>

          <div className="flex items-center gap-2">
            {workspaceId > 0 && (activeTab === 'board' || activeTab === 'backlog') && (
              <div className="flex items-center gap-1">
                <select
                  value={selectedProjectId ?? ''}
                  onChange={(e) => setSelectedProjectId(Number(e.target.value))}
                  className="text-xs border border-slate-700 rounded-lg px-2.5 py-1.5 bg-slate-800 text-slate-100 font-medium outline-none focus:border-indigo-500"
                >
                  {(projectsQuery.data ?? []).length === 0 ? (
                    <option value="">프로젝트 없음</option>
                  ) : (
                    (projectsQuery.data ?? []).map((p) => (
                      <option key={p.id} value={p.id}>
                        [{p.projectKey}] {p.name}
                      </option>
                    ))
                  )}
                </select>
                <button
                  type="button"
                  onClick={() => {
                    setProjectFormError(null);
                    setShowNewProject((prev) => !prev);
                  }}
                  className="p-1.5 rounded-lg bg-slate-800 hover:bg-indigo-600 text-slate-200 hover:text-white transition"
                  title="새 프로젝트 생성"
                >
                  <Plus className="w-3.5 h-3.5" />
                </button>
              </div>
            )}

            <button
              type="button"
              disabled={workspaceId === 0}
              onClick={() => setSearchOpen(true)}
              title={workspaceId === 0 ? '워크스페이스 선택 후 사용 가능' : '통합 검색 (Ctrl+K)'}
              className="flex items-center gap-2 px-3 py-1.5 rounded-lg bg-slate-800/90 border border-slate-700 hover:border-indigo-500/60 hover:bg-slate-800 text-xs text-slate-200 disabled:opacity-40 disabled:cursor-not-allowed transition"
            >
              <Search className="w-3.5 h-3.5 text-indigo-400" />
              <span className="hidden sm:inline">검색</span>
              <kbd className="px-1.5 py-0.5 text-[10px] rounded bg-slate-900 text-slate-300 font-mono border border-slate-700">
                Ctrl+K
              </kbd>
            </button>

            <div className="relative">
              <button
                type="button"
                disabled={workspaceId === 0}
                onClick={() => setShowNotifications((prev) => !prev)}
                className="relative p-1.5 rounded-lg hover:bg-slate-800 text-slate-300 hover:text-white disabled:opacity-40 disabled:cursor-not-allowed transition"
                title={workspaceId === 0 ? '워크스페이스 선택 후 사용 가능' : '멘션 및 워처 알림함'}
              >
                <Bell className="w-4 h-4" />
                {unreadNotifCount > 0 && (
                  <span className="absolute -top-1 -right-1 min-w-[16px] h-4 px-1 rounded-full bg-rose-500 text-white text-[10px] font-bold flex items-center justify-center">
                    {unreadNotifCount > 99 ? '99+' : unreadNotifCount}
                  </span>
                )}
              </button>

              {showNotifications && (
                <div className="absolute right-0 mt-2 w-80 sm:w-96 bg-white text-slate-800 rounded-2xl shadow-2xl border border-slate-200 z-50 overflow-hidden">
                  <div className="px-3.5 py-2.5 bg-slate-50 border-b border-slate-200 flex items-center justify-between text-xs">
                    <span className="font-bold text-slate-800">
                      알림함 (미읽음 {unreadNotifCount}건)
                    </span>
                    <div className="flex items-center gap-2">
                      {unreadNotifCount > 0 && (
                        <button
                          type="button"
                          onClick={async () => {
                            await nexusApi.markAllNotificationsRead(workspaceId);
                            void queryClient.invalidateQueries({ queryKey: ['notifications', workspaceId] });
                          }}
                          className="text-indigo-600 hover:underline flex items-center gap-1 font-medium"
                        >
                          <CheckCheck className="w-3.5 h-3.5" />
                          모두 읽음
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => setShowNotifications(false)}
                        className="text-slate-400 hover:text-slate-700"
                      >
                        <X className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                  <div className="max-h-80 overflow-y-auto divide-y divide-slate-100">
                    {notificationsList.length === 0 ? (
                      <div className="py-8 text-center text-xs text-slate-400">
                        수신된 @멘션 또는 워처 알림이 없습니다.
                      </div>
                    ) : (
                      notificationsList.map((notif) => (
                        <button
                          key={notif.id}
                          type="button"
                          onClick={() => void handleOpenNotification(notif)}
                          className={`w-full text-left px-3.5 py-2.5 hover:bg-indigo-50/70 transition text-xs space-y-1 ${
                            notif.read ? 'bg-white' : 'bg-indigo-50/40'
                          }`}
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span
                              className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${
                                notif.notificationType === 'COMMENT_MENTION'
                                  ? 'bg-indigo-100 text-indigo-700'
                                  : 'bg-cyan-100 text-cyan-700'
                              }`}
                            >
                              {notif.notificationType === 'COMMENT_MENTION' ? '@멘션' : '지켜보는 작업'}
                            </span>
                            <span className="font-mono text-[10px] text-slate-500">
                              {notif.issueKey}
                              {!notif.read && ' · 새 알림'}
                            </span>
                          </div>
                          <p className="text-slate-800 font-medium line-clamp-2">{notif.message}</p>
                          <div className="text-[10px] text-slate-400">
                            {new Date(notif.createdAt).toLocaleString('ko-KR')}
                          </div>
                        </button>
                      ))
                    )}
                  </div>
                </div>
              )}
            </div>

            <button
              type="button"
              disabled={workspaceId === 0}
              onClick={() => {
                setInviteFormError(null);
                setShowInvite((prev) => !prev);
              }}
              className="p-1.5 rounded-lg hover:bg-slate-800 text-slate-300 hover:text-white disabled:opacity-40 disabled:cursor-not-allowed transition"
              title={workspaceId === 0 ? '워크스페이스 선택 후 사용 가능' : '멤버 초대'}
            >
              <UserPlus className="w-4 h-4" />
            </button>
          </div>
        </header>

      {showNewWorkspace && (
        <form
          onSubmit={(e) => void handleCreateWorkspace(e)}
          className="bg-indigo-50 border-b border-indigo-200 px-6 py-2.5 flex flex-wrap items-center gap-2 text-xs"
        >
          <span className="font-semibold text-indigo-950">새 워크스페이스:</span>
          <input
            type="text"
            value={newWorkspaceName}
            onChange={(e) => setNewWorkspaceName(e.target.value)}
            placeholder="이름 (예: 결제개발팀)"
            required
            minLength={2}
            maxLength={120}
            className="w-48 border border-indigo-200 rounded px-2 py-1 bg-white"
          />
          <input
            type="text"
            value={newWorkspaceSlug}
            onChange={(e) => setNewWorkspaceSlug(e.target.value)}
            placeholder="슬러그 (영소문자/숫자/-, 예: pay-team)"
            required
            pattern="^[a-z0-9-]{2,40}$"
            className="w-56 border border-indigo-200 rounded px-2 py-1 bg-white font-mono"
          />
          <input
            type="text"
            value={newWorkspaceDesc}
            onChange={(e) => setNewWorkspaceDesc(e.target.value)}
            placeholder="설명 (선택)"
            maxLength={500}
            className="w-56 border border-indigo-200 rounded px-2 py-1 bg-white"
          />
          <button
            type="submit"
            disabled={creatingWorkspace}
            className="px-3 py-1 rounded bg-indigo-600 text-white font-medium hover:bg-indigo-700 disabled:opacity-50"
          >
            생성
          </button>
          <button
            type="button"
            onClick={() => setShowNewWorkspace(false)}
            className="px-2 py-1 text-slate-500 hover:text-slate-700"
          >
            닫기
          </button>
          {workspaceFormError && <span className="text-red-600 font-medium">{workspaceFormError}</span>}
        </form>
      )}

      {showNewProject && workspaceId > 0 && (
        <form
          onSubmit={async (e) => {
            e.preventDefault();
            try {
              setProjectFormError(null);
              const created = await nexusApi.createProject(workspaceId, {
                projectKey: newProjectKey.trim().toUpperCase(),
                name: newProjectName.trim(),
              });
              setNewProjectKey('');
              setNewProjectName('');
              setShowNewProject(false);
              setSelectedProjectId(created.id);
              refreshProjectData();
            } catch (err) {
              setProjectFormError(extractErrorMessage(err));
            }
          }}
          className="bg-blue-50 border-b border-blue-200 px-6 py-2.5 flex flex-wrap items-center gap-2 text-xs"
        >
          <span className="font-semibold text-blue-900">새 트래커 프로젝트:</span>
          <input
            type="text"
            value={newProjectKey}
            onChange={(e) => setNewProjectKey(e.target.value)}
            placeholder="키 (예: PAY)"
            required
            className="w-28 border border-blue-200 rounded px-2 py-1 uppercase bg-white"
          />
          <input
            type="text"
            value={newProjectName}
            onChange={(e) => setNewProjectName(e.target.value)}
            placeholder="프로젝트 이름"
            required
            className="w-56 border border-blue-200 rounded px-2 py-1 bg-white"
          />
          <button type="submit" className="px-3 py-1 rounded bg-blue-600 text-white font-medium">
            생성
          </button>
          {projectFormError && <span className="text-red-600 font-medium">{projectFormError}</span>}
        </form>
      )}

      {showInvite && workspaceId > 0 && (() => {
        const currentRole = membersQuery.data?.find((m) => m.userId === user.id)?.role;
        const isAdmin = currentRole === 'ADMIN';
        return (
          <div className="bg-white border-b border-slate-200 px-6 py-4 space-y-3 text-xs shadow-sm">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="font-bold text-slate-800">
                워크스페이스 멤버 관리 ({(membersQuery.data ?? []).length}명)
              </span>
              <button
                type="button"
                onClick={() => setShowInvite(false)}
                className="text-slate-400 hover:text-slate-700"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            {isAdmin && (
              <form
                onSubmit={async (e) => {
                  e.preventDefault();
                  try {
                    setInviteFormError(null);
                    await nexusApi.addMember(workspaceId, inviteEmail.trim(), inviteRole);
                    setInviteEmail('');
                    void queryClient.invalidateQueries({ queryKey: ['members', workspaceId] });
                  } catch (err) {
                    setInviteFormError(extractErrorMessage(err));
                  }
                }}
                className="flex flex-wrap items-center gap-2"
              >
                <input
                  type="email"
                  value={inviteEmail}
                  onChange={(e) => setInviteEmail(e.target.value)}
                  placeholder="가입된 사용자 이메일"
                  required
                  className="w-64 border border-slate-300 rounded-lg px-2.5 py-1.5 bg-white outline-none focus:border-indigo-500"
                />
                <select
                  value={inviteRole}
                  onChange={(e) => setInviteRole(e.target.value as WorkspaceRole)}
                  className="border border-slate-300 rounded-lg px-2 py-1.5 bg-white"
                >
                  <option value="ADMIN">ADMIN</option>
                  <option value="MEMBER">MEMBER</option>
                  <option value="VIEWER">VIEWER</option>
                </select>
                <button
                  type="submit"
                  className="px-3 py-1.5 rounded-lg bg-indigo-600 hover:bg-indigo-700 text-white font-semibold"
                >
                  멤버 초대
                </button>
              </form>
            )}
            {inviteFormError && (
              <div className="p-2 rounded bg-rose-50 border border-rose-200 text-rose-700 font-medium">
                {inviteFormError}
              </div>
            )}
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-2 max-h-48 overflow-y-auto">
              {(membersQuery.data ?? []).map((member) => (
                <div
                  key={member.userId}
                  className="flex items-center justify-between gap-2 px-3 py-2 rounded-lg border border-slate-200 bg-slate-50"
                >
                  <div className="flex items-center gap-2 min-w-0">
                    <span
                      className="w-6 h-6 rounded-full text-white text-[10px] font-bold flex items-center justify-center shrink-0"
                      style={{ backgroundColor: member.avatarColor }}
                    >
                      {member.displayName.slice(0, 1)}
                    </span>
                    <div className="min-w-0">
                      <div className="font-semibold text-slate-800 truncate">{member.displayName}</div>
                      <div className="text-[10px] text-slate-500 truncate">{member.email}</div>
                    </div>
                  </div>
                  <div className="flex items-center gap-1 shrink-0">
                    {isAdmin ? (
                      <>
                        <select
                          value={member.role}
                          onChange={async (e) => {
                            try {
                              setInviteFormError(null);
                              await nexusApi.updateMemberRole(
                                workspaceId,
                                member.userId,
                                e.target.value as WorkspaceRole
                              );
                              void queryClient.invalidateQueries({ queryKey: ['members', workspaceId] });
                              void queryClient.invalidateQueries({ queryKey: ['workspaces'] });
                            } catch (err) {
                              setInviteFormError(extractErrorMessage(err));
                            }
                          }}
                          className="text-[11px] border border-slate-300 rounded px-1.5 py-0.5 bg-white"
                        >
                          <option value="ADMIN">ADMIN</option>
                          <option value="MEMBER">MEMBER</option>
                          <option value="VIEWER">VIEWER</option>
                        </select>
                        <button
                          type="button"
                          onClick={async () => {
                            try {
                              setInviteFormError(null);
                              await nexusApi.removeMember(workspaceId, member.userId);
                              void queryClient.invalidateQueries({ queryKey: ['members', workspaceId] });
                              void queryClient.invalidateQueries({ queryKey: ['workspaces'] });
                            } catch (err) {
                              setInviteFormError(extractErrorMessage(err));
                            }
                          }}
                          className="p-1 rounded text-slate-400 hover:text-rose-600 hover:bg-rose-50"
                          title="멤버 제거"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </>
                    ) : (
                      <span className="px-2 py-0.5 rounded bg-slate-200 text-slate-700 font-semibold text-[10px]">
                        {member.role}
                      </span>
                    )}
                  </div>
                </div>
              ))}
            </div>
          </div>
        );
      })()}

      <main className="flex-1 p-5 max-w-[1640px] w-full mx-auto">
        {workspacesQuery.isLoading && (
          <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-500">
            워크스페이스 목록을 불러오는 중입니다...
          </div>
        )}

        {workspacesQuery.isError && (
          <div className="max-w-lg mx-auto mt-10 bg-white rounded-xl border border-red-200 shadow-sm p-6 space-y-4 text-center">
            <h2 className="text-base font-bold text-red-700">워크스페이스 목록을 불러오지 못했습니다</h2>
            <p className="text-xs text-slate-600 break-all">
              {extractErrorMessage(workspacesQuery.error, '백엔드 API 연결 또는 인증 상태를 확인하세요.')}
            </p>
            <div className="flex justify-center gap-2">
              <button
                type="button"
                onClick={() => void workspacesQuery.refetch()}
                className="px-4 py-2 rounded-lg bg-blue-600 text-white text-xs font-semibold hover:bg-blue-700"
              >
                다시 시도
              </button>
              <button
                type="button"
                onClick={onLogout}
                className="px-4 py-2 rounded-lg border border-slate-200 text-xs font-medium text-slate-700 hover:bg-slate-50"
              >
                다시 로그인
              </button>
            </div>
          </div>
        )}

        {!workspacesQuery.isLoading && !workspacesQuery.isError && workspaceId === 0 && (
          <div className="max-w-xl mx-auto mt-8 bg-white rounded-2xl border border-slate-200 shadow-sm p-7 space-y-5">
            <div className="space-y-1.5">
              <h2 className="text-lg font-bold text-slate-900">
                환영합니다, {user.displayName}님! 워크스페이스를 시작하세요
              </h2>
              <p className="text-xs text-slate-600 leading-relaxed">
                현재 계정(<span className="font-mono font-semibold text-slate-800">{user.email}</span>)은 아직 소속된
                워크스페이스가 없습니다. 아래에서 새 워크스페이스를 바로 생성하거나, 기존 팀 관리자에게 위 이메일로 멤버
                초대를 요청하세요.
              </p>
            </div>

            {workspaceFormError && (
              <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">
                {workspaceFormError}
              </div>
            )}

            <form onSubmit={(e) => void handleCreateWorkspace(e)} className="space-y-3 text-xs">
              <div>
                <label className="block font-semibold text-slate-700 mb-1">워크스페이스 이름</label>
                <input
                  type="text"
                  required
                  minLength={2}
                  maxLength={120}
                  value={newWorkspaceName}
                  onChange={(e) => setNewWorkspaceName(e.target.value)}
                  placeholder="예: My Team Workspace"
                  className="w-full border border-slate-200 rounded-lg px-3 py-2 text-sm outline-none focus:border-blue-500"
                />
              </div>
              <div>
                <label className="block font-semibold text-slate-700 mb-1">
                  슬러그 (영문 소문자, 숫자, 하이픈 2~40자)
                </label>
                <input
                  type="text"
                  required
                  pattern="^[a-z0-9-]{2,40}$"
                  value={newWorkspaceSlug}
                  onChange={(e) => setNewWorkspaceSlug(e.target.value)}
                  placeholder="예: my-team"
                  className="w-full border border-slate-200 rounded-lg px-3 py-2 text-sm font-mono outline-none focus:border-blue-500"
                />
              </div>
              <div>
                <label className="block font-semibold text-slate-700 mb-1">설명 (선택)</label>
                <input
                  type="text"
                  maxLength={500}
                  value={newWorkspaceDesc}
                  onChange={(e) => setNewWorkspaceDesc(e.target.value)}
                  placeholder="팀 업무 및 프로젝트 협업 공간"
                  className="w-full border border-slate-200 rounded-lg px-3 py-2 text-sm outline-none focus:border-blue-500"
                />
              </div>
              <button
                type="submit"
                disabled={creatingWorkspace}
                className="w-full py-2.5 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 text-white text-sm font-semibold hover:from-indigo-700 hover:to-violet-700 shadow-md shadow-indigo-500/20 disabled:opacity-50 transition"
              >
                {creatingWorkspace ? '생성 중...' : '새 워크스페이스 만들기'}
              </button>
            </form>

            <div className="pt-4 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
              <span>이미 시드된 데모 프로젝트(차트·간트·이슈)를 체험하려면 로그아웃 후 Alice (ADMIN) 계정으로 로그인하세요.</span>
              <button
                type="button"
                onClick={onLogout}
                className="px-2.5 py-1 rounded border border-slate-200 text-slate-700 font-medium hover:bg-slate-50"
              >
                로그아웃
              </button>
            </div>
          </div>
        )}

        {workspaceId > 0 && activeTab === 'dashboard' && (
          dashboardQuery.isError ? (
            <div className="bg-white rounded-xl border border-red-200 p-6 text-center space-y-2 text-xs">
              <p className="font-bold text-red-700">대시보드를 불러오지 못했습니다</p>
              <p className="text-slate-600">{extractErrorMessage(dashboardQuery.error)}</p>
              <button
                type="button"
                onClick={() => void dashboardQuery.refetch()}
                className="px-3 py-1.5 rounded bg-blue-600 text-white font-semibold"
              >
                다시 시도
              </button>
            </div>
          ) : (
            <DashboardView
              summary={dashboardQuery.data}
              projects={projectsQuery.data ?? []}
              selectedProjectId={analyticsProjectId}
              onSelectProjectId={setAnalyticsProjectId}
              onOpenIssue={setDrawerIssueKey}
              onNavigateExplorer={(preset) => {
                setExplorerPreset(preset);
                setActiveTab('explorer');
              }}
            />
          )
        )}

        {workspaceId > 0 && activeTab === 'explorer' && (
          <IssueExplorerView
            issues={dashboardQuery.data?.allIssues ?? []}
            projects={projectsQuery.data ?? []}
            members={membersQuery.data ?? []}
            currentUserId={user.id}
            initialPreset={explorerPreset}
            onOpenIssue={setDrawerIssueKey}
          />
        )}

        {workspaceId > 0 && activeTab === 'gantt' && (
          <WbsGanttView
            workspaceId={workspaceId}
            items={wbsGanttQuery.data ?? []}
            projects={projectsQuery.data ?? []}
            selectedProjectId={analyticsProjectId}
            onSelectProjectId={setAnalyticsProjectId}
            onOpenIssue={setDrawerIssueKey}
            onRefresh={refreshProjectData}
          />
        )}

        {workspaceId > 0 && (activeTab === 'board' || activeTab === 'backlog') && (
          projectsQuery.isLoading ? (
            <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-500">
              프로젝트 정보를 불러오는 중입니다...
            </div>
          ) : currentProject ? (
            <WorkBoardView
              workspaceId={workspaceId}
              project={currentProject}
              sprints={sprintsQuery.data ?? []}
              issues={issuesQuery.data ?? []}
              taskOverviews={taskOverviewsQuery.data ?? []}
              spaces={spacesQuery.data ?? []}
              members={membersQuery.data ?? []}
              mode={activeTab}
              onRefresh={refreshProjectData}
              onOpenIssue={setDrawerIssueKey}
              onReleaseNotesCreated={(spaceId, pageId) => {
                setSelectedSpaceId(spaceId);
                setSelectedPageId(pageId);
                setActiveTab('wiki');
                refreshProjectData();
              }}
            />
          ) : (
            <div className="max-w-lg mx-auto mt-10 bg-white rounded-xl border border-slate-200 p-7 text-center space-y-3">
              <h2 className="text-base font-bold text-slate-900">생성된 트래커 프로젝트가 없습니다</h2>
              <p className="text-xs text-slate-500">
                보드와 백로그를 사용하려면 워크스페이스 안에 최소 1개의 프로젝트를 먼저 생성해야 합니다.
              </p>
              <button
                type="button"
                onClick={() => {
                  setProjectFormError(null);
                  setShowNewProject(true);
                }}
                className="px-4 py-2 rounded-lg bg-gradient-to-r from-indigo-600 to-violet-600 text-white text-xs font-semibold hover:from-indigo-700 hover:to-violet-700 shadow-sm"
              >
                첫 트래커 프로젝트 만들기
              </button>
            </div>
          )
        )}

        {workspaceId > 0 && activeTab === 'my-tasks' && (
          <MyTasksView
            workspaceId={workspaceId}
            tasks={myTasksQuery.data ?? []}
            projects={projectsQuery.data ?? []}
            onOpenIssue={setDrawerIssueKey}
            onRefresh={refreshProjectData}
          />
        )}

        {workspaceId > 0 && activeTab === 'wiki' && (
          <KnowledgeWikiView
            workspaceId={workspaceId}
            currentUserId={user.id}
            spaces={spacesQuery.data ?? []}
            selectedSpaceId={selectedSpaceId}
            selectedPageId={selectedPageId}
            projects={projectsQuery.data ?? []}
            allIssues={issuesQuery.data ?? []}
            members={membersQuery.data ?? []}
            onSelectSpace={(id) => {
              setSelectedSpaceId(id);
              setSelectedPageId(null);
            }}
            onSelectPage={setSelectedPageId}
            onOpenIssue={setDrawerIssueKey}
            onRefreshGlobal={refreshProjectData}
          />
        )}

        {workspaceId > 0 && activeTab === 'github' && (
          <GithubIntegrationPanel
            workspaceId={workspaceId}
            integrations={githubIntegrationsQuery.data ?? []}
            bindings={githubBindingsQuery.data ?? []}
            projects={projectsQuery.data ?? []}
            issues={issuesQuery.data ?? []}
            onRefresh={refreshProjectData}
            onOpenIssue={setDrawerIssueKey}
          />
        )}

        {workspaceId > 0 && activeTab === 'activity' && (
          <ActivityFeedPanel
            activities={activitiesQuery.data ?? []}
            onOpenPageById={(pageId) => {
              setSelectedPageId(pageId);
              setActiveTab('wiki');
            }}
          />
        )}
      </main>

      {showCreateIssueModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          onClick={() => setShowCreateIssueModal(false)}
        >
          <form
            onSubmit={(e) => void handleGlobalCreateIssue(e)}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-lg bg-white rounded-xl shadow-2xl border border-slate-200 p-5 space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-200 pb-3">
              <h2 className="text-base font-bold text-slate-900">새 이슈 만들기</h2>
              <button
                type="button"
                onClick={() => setShowCreateIssueModal(false)}
                className="text-slate-400 hover:text-slate-700"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            {createError && (
              <div className="p-2.5 rounded bg-red-50 border border-red-200 text-xs text-red-700">
                {createError}
              </div>
            )}
            {(projectsQuery.data ?? []).length === 0 && (
              <div className="p-3 rounded bg-amber-50 border border-amber-200 text-xs text-amber-800 flex items-center justify-between gap-2">
                <span>이슈를 만들려면 먼저 프로젝트를 1개 이상 생성해야 합니다.</span>
                <button
                  type="button"
                  onClick={() => {
                    setShowCreateIssueModal(false);
                    setProjectFormError(null);
                    setShowNewProject(true);
                  }}
                  className="px-2.5 py-1 rounded bg-blue-600 text-white font-semibold shrink-0 hover:bg-blue-700"
                >
                  프로젝트 만들기
                </button>
              </div>
            )}
            <div className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <label className="block text-slate-500 mb-1">프로젝트</label>
                <select
                  value={createProjId}
                  onChange={(e) => setCreateProjId(Number(e.target.value))}
                  className="w-full border border-slate-200 rounded-md px-2.5 py-2"
                >
                  {(projectsQuery.data ?? []).map((p) => (
                    <option key={p.id} value={p.id}>
                      [{p.projectKey}] {p.name}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-slate-500 mb-1">이슈 유형</label>
                <select
                  value={createType}
                  onChange={(e) => setCreateType(e.target.value as IssueType)}
                  className="w-full border border-slate-200 rounded-md px-2.5 py-2"
                >
                  {(['EPIC', 'STORY', 'TASK', 'BUG', 'SUBTASK'] as IssueType[]).map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-slate-500 mb-1">우선순위</label>
                <select
                  value={createPriority}
                  onChange={(e) => setCreatePriority(e.target.value as IssuePriority)}
                  className="w-full border border-slate-200 rounded-md px-2.5 py-2"
                >
                  {(['HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST'] as IssuePriority[]).map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-slate-500 mb-1">담당자</label>
                <select
                  value={createAssigneeId}
                  onChange={(e) => setCreateAssigneeId(e.target.value)}
                  className="w-full border border-slate-200 rounded-md px-2.5 py-2"
                >
                  <option value="">미배정</option>
                  {(membersQuery.data ?? []).map((m) => (
                    <option key={m.userId} value={m.userId}>
                      {m.displayName}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            <div className="space-y-2 text-xs">
              <label className="block text-slate-500">요약 (제목)</label>
              <input
                type="text"
                required
                value={createTitle}
                onChange={(e) => setCreateTitle(e.target.value)}
                placeholder="이슈 제목을 입력하세요..."
                className="w-full border border-slate-200 rounded-md px-3 py-2 text-sm outline-none focus:border-blue-500"
              />
            </div>
            <div className="space-y-2 text-xs">
              <label className="block text-slate-500">설명</label>
              <textarea
                rows={3}
                value={createDesc}
                onChange={(e) => setCreateDesc(e.target.value)}
                placeholder="상세 내용을 입력하세요..."
                className="w-full border border-slate-200 rounded-md px-3 py-2 text-sm outline-none focus:border-blue-500"
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowCreateIssueModal(false)}
                className="px-4 py-2 rounded-md border border-slate-200 text-xs text-slate-600 hover:bg-slate-50"
              >
                취소
              </button>
              <button
                type="submit"
                className="px-4 py-2 rounded-lg bg-gradient-to-r from-indigo-600 to-violet-600 text-white text-xs font-semibold hover:from-indigo-700 hover:to-violet-700 shadow-sm"
              >
                작업 생성
              </button>
            </div>
          </form>
        </div>
      )}

      {workspaceId > 0 && (
        <CommandPaletteModal
          workspaceId={workspaceId}
          open={searchOpen}
          onClose={() => setSearchOpen(false)}
          onSelectIssue={setDrawerIssueKey}
          onSelectPage={(spaceId, pageId) => {
            setSelectedSpaceId(spaceId);
            setSelectedPageId(pageId);
            setActiveTab('wiki');
          }}
        />
      )}

      {commentNotice && (
        <div className="fixed bottom-5 right-5 z-50 max-w-sm bg-slate-900 text-white rounded-xl shadow-xl border border-slate-700 p-3.5 text-xs space-y-1.5">
          <div className="flex items-center justify-between gap-3">
            <span className="font-semibold text-blue-300">
              {commentNotice.actorName} · {commentNotice.issueKey}
            </span>
            <button
              type="button"
              onClick={() => setCommentNotice(null)}
              className="text-slate-400 hover:text-white"
            >
              닫기
            </button>
          </div>
          {commentNotice.preview && (
            <p className="text-slate-200 line-clamp-2">{commentNotice.preview}</p>
          )}
          <button
            type="button"
            onClick={() => {
              setDrawerIssueKey(commentNotice.issueKey);
              setCommentNotice(null);
            }}
            className="text-blue-400 hover:underline font-medium"
          >
            이슈 바로 열기 →
          </button>
        </div>
      )}

      {showPasswordModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4"
          onClick={() => setShowPasswordModal(false)}
        >
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              try {
                setPasswordUpdating(true);
                setPasswordFormError(null);
                await nexusApi.changePassword(currentPassword, newPassword);
                setShowPasswordModal(false);
                onLogout();
              } catch (err) {
                setPasswordFormError(extractErrorMessage(err));
              } finally {
                setPasswordUpdating(false);
              }
            }}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-sm bg-white rounded-2xl shadow-2xl border border-slate-200 p-5 space-y-4 text-xs"
          >
            <div className="flex items-center justify-between border-b border-slate-200 pb-3">
              <h2 className="text-sm font-bold text-slate-900">비밀번호 변경</h2>
              <button
                type="button"
                onClick={() => setShowPasswordModal(false)}
                className="text-slate-400 hover:text-slate-700"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <p className="text-slate-500 leading-relaxed">
              비밀번호를 변경하면 보안을 위해 모든 기존 세션이 만료되며 다시 로그인해야 합니다.
            </p>
            {passwordFormError && (
              <div className="p-2.5 rounded-lg bg-rose-50 border border-rose-200 text-rose-700">
                {passwordFormError}
              </div>
            )}
            <div className="space-y-1">
              <label className="block font-semibold text-slate-700">현재 비밀번호</label>
              <input
                type="password"
                required
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                className="w-full border border-slate-200 rounded-lg px-3 py-2 text-sm outline-none focus:border-indigo-500"
              />
            </div>
            <div className="space-y-1">
              <label className="block font-semibold text-slate-700">새 비밀번호 (영문+숫자 8~64자)</label>
              <input
                type="password"
                required
                minLength={8}
                maxLength={64}
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                className="w-full border border-slate-200 rounded-lg px-3 py-2 text-sm outline-none focus:border-indigo-500"
              />
            </div>
            <div className="flex justify-end gap-2 pt-1">
              <button
                type="button"
                onClick={() => setShowPasswordModal(false)}
                className="px-3.5 py-2 rounded-lg border border-slate-200 text-slate-600 hover:bg-slate-50"
              >
                취소
              </button>
              <button
                type="submit"
                disabled={passwordUpdating}
                className="px-3.5 py-2 rounded-lg bg-gradient-to-r from-indigo-600 to-violet-600 text-white font-semibold disabled:opacity-50"
              >
                {passwordUpdating ? '변경 중...' : '변경 후 재로그인'}
              </button>
            </div>
          </form>
        </div>
      )}

      {workspaceId > 0 && (
        <IssueDetailDrawer
          workspaceId={workspaceId}
          issueKey={drawerIssueKey}
          issueCreatedAt={activeIssueCreatedAt}
          projects={projectsQuery.data ?? []}
          members={membersQuery.data ?? []}
          githubBindings={githubBindingsQuery.data ?? []}
          currentUserId={user.id}
          currentUserRole={membersQuery.data?.find((m) => m.userId === user.id)?.role}
          onClose={() => setDrawerIssueKey(null)}
          onIssueUpdated={refreshProjectData}
          onOpenIssueKey={setDrawerIssueKey}
          onNavigateToPage={(spaceId, pageId) => {
            setSelectedSpaceId(spaceId);
            setSelectedPageId(pageId);
            setActiveTab('wiki');
          }}
        />
      )}
      </div>
    </div>
  );
};
