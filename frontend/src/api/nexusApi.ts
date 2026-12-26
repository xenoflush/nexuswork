import { apiClient, refreshAccessToken, tokenStorage } from './client';
import type {
  ActivityLog,
  ApiResponse,
  AttachmentItem,
  AuthResponse,
  BacklinkPage,
  ChecklistItem,
  DashboardSummary,
  EditorPresence,
  EntityType,
  GithubBranchLink,
  GithubIntegration,
  GithubRepoBinding,
  IssueComment,
  IssueDevPanel,
  IssuePriority,
  IssueRelationItem,
  IssueRelationType,
  IssueSummary,
  IssueTaskOverview,
  IssueTaskPanel,
  IssueType,
  LabelItem,
  MyTaskItem,
  NotificationItem,
  NotificationSummary,
  PageBreadcrumb,
  PageDetail,
  PageDraft,
  PagePermission,
  PagePermissionType,
  PageTreeItem,
  PageVersion,
  Project,
  Space,
  Sprint,
  StatusCategory,
  UnifiedSearchResult,
  UserProfile,
  WatcherSummary,
  WbsGanttItem,
  WebhookProcessResult,
  WorkspaceMember,
  WorkspaceRole,
  WorkspaceSummary,
} from '../types/nexus';

export const nexusApi = {
  // Auth
  login: async (email: string, password: string): Promise<AuthResponse> => {
    const res = await apiClient.post<ApiResponse<AuthResponse>>('/auth/login', { email, password });
    return res.data.data;
  },
  register: async (email: string, password: string, displayName: string): Promise<AuthResponse> => {
    const res = await apiClient.post<ApiResponse<AuthResponse>>('/auth/register', { email, password, displayName });
    return res.data.data;
  },
  getMe: async (): Promise<UserProfile> => {
    const res = await apiClient.get<ApiResponse<UserProfile>>('/auth/me');
    return res.data.data;
  },
  logout: async (): Promise<void> => {
    const refreshToken = tokenStorage.getRefreshToken();
    await apiClient.post('/auth/logout', refreshToken ? { refreshToken } : {});
  },
  changePassword: async (currentPassword: string, newPassword: string): Promise<void> => {
    await apiClient.patch('/auth/password', { currentPassword, newPassword });
  },

  // Workspaces & Members
  listWorkspaces: async (): Promise<WorkspaceSummary[]> => {
    const res = await apiClient.get<ApiResponse<WorkspaceSummary[]>>('/workspaces');
    return res.data.data;
  },
  createWorkspace: async (payload: { slug: string; name: string; description?: string }): Promise<WorkspaceSummary> => {
    const res = await apiClient.post<ApiResponse<WorkspaceSummary>>('/workspaces', payload);
    return res.data.data;
  },
  listMembers: async (workspaceId: number): Promise<WorkspaceMember[]> => {
    const res = await apiClient.get<ApiResponse<WorkspaceMember[]>>(`/workspaces/${workspaceId}/members`);
    return res.data.data;
  },
  addMember: async (workspaceId: number, email: string, role: WorkspaceRole): Promise<WorkspaceMember> => {
    const res = await apiClient.post<ApiResponse<WorkspaceMember>>(`/workspaces/${workspaceId}/members`, { email, role });
    return res.data.data;
  },
  updateMemberRole: async (
    workspaceId: number,
    targetUserId: number,
    role: WorkspaceRole
  ): Promise<WorkspaceMember> => {
    const res = await apiClient.patch<ApiResponse<WorkspaceMember>>(
      `/workspaces/${workspaceId}/members/${targetUserId}`,
      { role }
    );
    return res.data.data;
  },
  removeMember: async (workspaceId: number, targetUserId: number): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/members/${targetUserId}`);
  },
  archiveIssue: async (workspaceId: number, projectId: number, issueId: number): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}`);
  },

  // 작업 트래커 Projects, Sprints, Issues
  listProjects: async (workspaceId: number): Promise<Project[]> => {
    const res = await apiClient.get<ApiResponse<Project[]>>(`/workspaces/${workspaceId}/projects`);
    return res.data.data;
  },
  createProject: async (
    workspaceId: number,
    payload: { projectKey: string; name: string; description?: string }
  ): Promise<Project> => {
    const res = await apiClient.post<ApiResponse<Project>>(`/workspaces/${workspaceId}/projects`, payload);
    return res.data.data;
  },
  addWorkflowStatus: async (
    workspaceId: number,
    projectId: number,
    payload: { name: string; category: StatusCategory; color?: string }
  ) => {
    const res = await apiClient.post(`/workspaces/${workspaceId}/projects/${projectId}/statuses`, payload);
    return res.data.data;
  },
  listSprints: async (workspaceId: number, projectId: number): Promise<Sprint[]> => {
    const res = await apiClient.get<ApiResponse<Sprint[]>>(
      `/workspaces/${workspaceId}/projects/${projectId}/sprints`
    );
    return res.data.data;
  },
  createSprint: async (
    workspaceId: number,
    projectId: number,
    payload: { name: string; goal?: string }
  ): Promise<Sprint> => {
    const res = await apiClient.post<ApiResponse<Sprint>>(
      `/workspaces/${workspaceId}/projects/${projectId}/sprints`,
      payload
    );
    return res.data.data;
  },
  startSprint: async (workspaceId: number, projectId: number, sprintId: number): Promise<Sprint> => {
    const res = await apiClient.post<ApiResponse<Sprint>>(
      `/workspaces/${workspaceId}/projects/${projectId}/sprints/${sprintId}/start`,
      {}
    );
    return res.data.data;
  },
  closeSprint: async (
    workspaceId: number,
    projectId: number,
    sprintId: number,
    moveIncompleteToSprintId: number | null
  ): Promise<Sprint> => {
    const res = await apiClient.post<ApiResponse<Sprint>>(
      `/workspaces/${workspaceId}/projects/${projectId}/sprints/${sprintId}/close`,
      { moveIncompleteToSprintId }
    );
    return res.data.data;
  },
  listIssues: async (
    workspaceId: number,
    projectId: number,
    params?: { sprintId?: number; backlogOnly?: boolean; keyword?: string }
  ): Promise<IssueSummary[]> => {
    const res = await apiClient.get<ApiResponse<IssueSummary[]>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues`,
      { params }
    );
    return res.data.data;
  },
  getIssueByKey: async (workspaceId: number, issueKey: string): Promise<IssueSummary> => {
    const res = await apiClient.get<ApiResponse<IssueSummary>>(
      `/workspaces/${workspaceId}/issues/by-key/${encodeURIComponent(issueKey)}`
    );
    return res.data.data;
  },
  createIssue: async (
    workspaceId: number,
    projectId: number,
    payload: {
      title: string;
      descriptionText?: string;
      issueType?: IssueType;
      priority?: IssuePriority;
      statusId?: number;
      sprintId?: number | null;
      parentIssueId?: number | null;
      assigneeId?: number | null;
      storyPoints?: number | null;
    }
  ): Promise<IssueSummary> => {
    const res = await apiClient.post<ApiResponse<IssueSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues`,
      payload
    );
    return res.data.data;
  },
  updateIssue: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    payload: {
      title?: string;
      descriptionText?: string;
      issueType?: IssueType;
      priority?: IssuePriority;
      assigneeId?: number | null;
      storyPoints?: number | null;
      sprintId?: number | null;
      expectedVersion?: number | null;
      startDate?: string | null;
      dueDate?: string | null;
      updateSchedule?: boolean;
    }
  ): Promise<IssueSummary> => {
    const res = await apiClient.patch<ApiResponse<IssueSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}`,
      payload
    );
    return res.data.data;
  },
  moveIssue: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    payload: {
      targetStatusId?: number;
      targetSprintId?: number | null;
      updateSprint?: boolean;
      prevIssueId?: number | null;
      nextIssueId?: number | null;
    }
  ): Promise<IssueSummary> => {
    const res = await apiClient.post<ApiResponse<IssueSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/move`,
      {
        targetStatusId: payload.targetStatusId ?? null,
        targetSprintId: payload.targetSprintId ?? null,
        updateSprint: payload.updateSprint ?? false,
        prevIssueId: payload.prevIssueId ?? null,
        nextIssueId: payload.nextIssueId ?? null,
      }
    );
    return res.data.data;
  },
  listComments: async (workspaceId: number, projectId: number, issueId: number): Promise<IssueComment[]> => {
    const res = await apiClient.get<ApiResponse<IssueComment[]>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/comments`
    );
    return res.data.data;
  },
  addComment: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    payloadOrBody:
      | string
      | {
          body: string;
          parentCommentId?: number | null;
          shareToGithub?: boolean;
          mentionedUserIds?: number[];
        }
  ): Promise<IssueComment> => {
    const payload =
      typeof payloadOrBody === 'string'
        ? { body: payloadOrBody, parentCommentId: null, shareToGithub: false, mentionedUserIds: [] }
        : {
            body: payloadOrBody.body,
            parentCommentId: payloadOrBody.parentCommentId ?? null,
            shareToGithub: payloadOrBody.shareToGithub ?? false,
            mentionedUserIds: payloadOrBody.mentionedUserIds ?? [],
          };
    const res = await apiClient.post<ApiResponse<IssueComment>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/comments`,
      payload
    );
    return res.data.data;
  },
  updateComment: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    commentId: number,
    body: string
  ): Promise<IssueComment> => {
    const res = await apiClient.patch<ApiResponse<IssueComment>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/comments/${commentId}`,
      { body }
    );
    return res.data.data;
  },
  deleteComment: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    commentId: number
  ): Promise<void> => {
    await apiClient.delete(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/comments/${commentId}`
    );
  },
  updateReporter: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    reporterId: number
  ): Promise<IssueSummary> => {
    const res = await apiClient.patch<ApiResponse<IssueSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/reporter`,
      { reporterId }
    );
    return res.data.data;
  },
  listWatchers: async (
    workspaceId: number,
    projectId: number,
    issueId: number
  ): Promise<WatcherSummary> => {
    const res = await apiClient.get<ApiResponse<WatcherSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/watchers`
    );
    return res.data.data;
  },
  toggleWatch: async (
    workspaceId: number,
    projectId: number,
    issueId: number
  ): Promise<WatcherSummary> => {
    const res = await apiClient.post<ApiResponse<WatcherSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/watchers/toggle`
    );
    return res.data.data;
  },
  addWatcher: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    targetUserId: number
  ): Promise<WatcherSummary> => {
    const res = await apiClient.post<ApiResponse<WatcherSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/watchers/${targetUserId}`
    );
    return res.data.data;
  },
  removeWatcher: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    targetUserId: number
  ): Promise<WatcherSummary> => {
    const res = await apiClient.delete<ApiResponse<WatcherSummary>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/watchers/${targetUserId}`
    );
    return res.data.data;
  },

  // 지식 베이스 Spaces & Pages
  listSpaces: async (workspaceId: number): Promise<Space[]> => {
    const res = await apiClient.get<ApiResponse<Space[]>>(`/workspaces/${workspaceId}/spaces`);
    return res.data.data;
  },
  createSpace: async (
    workspaceId: number,
    payload: { spaceKey: string; name: string; description?: string }
  ): Promise<Space> => {
    const res = await apiClient.post<ApiResponse<Space>>(`/workspaces/${workspaceId}/spaces`, payload);
    return res.data.data;
  },
  getPageTree: async (workspaceId: number, spaceId: number): Promise<PageTreeItem[]> => {
    const res = await apiClient.get<ApiResponse<PageTreeItem[]>>(
      `/workspaces/${workspaceId}/spaces/${spaceId}/pages/tree`
    );
    return res.data.data;
  },
  createPage: async (
    workspaceId: number,
    spaceId: number,
    payload: { parentId?: number | null; title: string; contentJson?: string }
  ): Promise<PageDetail> => {
    const res = await apiClient.post<ApiResponse<PageDetail>>(
      `/workspaces/${workspaceId}/spaces/${spaceId}/pages`,
      payload
    );
    return res.data.data;
  },
  getPage: async (workspaceId: number, pageId: number): Promise<PageDetail> => {
    const res = await apiClient.get<ApiResponse<PageDetail>>(`/workspaces/${workspaceId}/pages/${pageId}`);
    return res.data.data;
  },
  getBreadcrumbs: async (workspaceId: number, pageId: number): Promise<PageBreadcrumb[]> => {
    const res = await apiClient.get<ApiResponse<PageBreadcrumb[]>>(
      `/workspaces/${workspaceId}/pages/${pageId}/breadcrumbs`
    );
    return res.data.data;
  },
  updatePage: async (
    workspaceId: number,
    pageId: number,
    payload: { title: string; contentJson: string; expectedVersion: number; changeSummary?: string }
  ): Promise<PageDetail> => {
    const res = await apiClient.put<ApiResponse<PageDetail>>(`/workspaces/${workspaceId}/pages/${pageId}`, payload);
    return res.data.data;
  },
  movePage: async (
    workspaceId: number,
    pageId: number,
    payload: { targetParentId: number | null; prevSiblingId?: number | null; nextSiblingId?: number | null }
  ): Promise<PageDetail> => {
    const res = await apiClient.post<ApiResponse<PageDetail>>(
      `/workspaces/${workspaceId}/pages/${pageId}/move`,
      payload
    );
    return res.data.data;
  },
  archivePage: async (workspaceId: number, pageId: number): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/pages/${pageId}`);
  },
  listVersions: async (workspaceId: number, pageId: number): Promise<PageVersion[]> => {
    const res = await apiClient.get<ApiResponse<PageVersion[]>>(
      `/workspaces/${workspaceId}/pages/${pageId}/versions`
    );
    return res.data.data;
  },
  restoreVersion: async (workspaceId: number, pageId: number, versionNo: number): Promise<PageDetail> => {
    const res = await apiClient.post<ApiResponse<PageDetail>>(
      `/workspaces/${workspaceId}/pages/${pageId}/versions/${versionNo}/restore`
    );
    return res.data.data;
  },
  saveDraft: async (
    workspaceId: number,
    pageId: number,
    payload: { title: string; contentJson: string }
  ): Promise<PageDraft> => {
    const res = await apiClient.put<ApiResponse<PageDraft>>(
      `/workspaces/${workspaceId}/pages/${pageId}/draft`,
      payload
    );
    return res.data.data;
  },
  getMyDraft: async (workspaceId: number, pageId: number): Promise<PageDraft | null> => {
    const res = await apiClient.get<ApiResponse<PageDraft | null>>(
      `/workspaces/${workspaceId}/pages/${pageId}/draft`
    );
    return res.data.data;
  },
  listPagePermissions: async (workspaceId: number, pageId: number): Promise<PagePermission[]> => {
    const res = await apiClient.get<ApiResponse<PagePermission[]>>(
      `/workspaces/${workspaceId}/pages/${pageId}/permissions`
    );
    return res.data.data;
  },
  updatePagePermissions: async (
    workspaceId: number,
    pageId: number,
    permissionType: PagePermissionType,
    allowedUserIds: number[]
  ): Promise<PagePermission[]> => {
    const res = await apiClient.put<ApiResponse<PagePermission[]>>(
      `/workspaces/${workspaceId}/pages/${pageId}/permissions`,
      { permissionType, allowedUserIds }
    );
    return res.data.data;
  },

  // Links, Search, Attachments, Presence, Activity
  deriveIssueFromPage: async (
    workspaceId: number,
    pageId: number,
    payload: {
      projectId: number;
      title: string;
      descriptionText?: string;
      issueType?: IssueType;
      priority?: IssuePriority;
      sprintId?: number | null;
      assigneeId?: number | null;
      appendEmbedToPage: boolean;
    }
  ): Promise<{ issue: IssueSummary; page: PageDetail }> => {
    const res = await apiClient.post<ApiResponse<{ issue: IssueSummary; page: PageDetail }>>(
      `/workspaces/${workspaceId}/pages/${pageId}/derive-issue`,
      payload
    );
    return res.data.data;
  },
  getIssueBacklinks: async (workspaceId: number, issueId: number): Promise<BacklinkPage[]> => {
    const res = await apiClient.get<ApiResponse<BacklinkPage[]>>(
      `/workspaces/${workspaceId}/issues/${issueId}/backlinks`
    );
    return res.data.data;
  },
  resolveIssueCards: async (workspaceId: number, issueKeys: string[]): Promise<IssueSummary[]> => {
    const res = await apiClient.post<ApiResponse<IssueSummary[]>>(
      `/workspaces/${workspaceId}/links/issue-cards`,
      { issueKeys }
    );
    return res.data.data;
  },
  searchUnified: async (workspaceId: number, query: string): Promise<UnifiedSearchResult[]> => {
    const res = await apiClient.get<ApiResponse<UnifiedSearchResult[]>>(
      `/workspaces/${workspaceId}/search`,
      { params: { q: query, limit: 25 } }
    );
    return res.data.data;
  },
  listAttachments: async (
    workspaceId: number,
    entityType: EntityType,
    entityId: number
  ): Promise<AttachmentItem[]> => {
    const res = await apiClient.get<ApiResponse<AttachmentItem[]>>(
      `/workspaces/${workspaceId}/attachments`,
      { params: { entityType, entityId } }
    );
    return res.data.data;
  },
  uploadAttachment: async (
    workspaceId: number,
    entityType: EntityType,
    entityId: number,
    file: File
  ): Promise<AttachmentItem> => {
    const formData = new FormData();
    formData.append('entityType', entityType);
    formData.append('entityId', String(entityId));
    formData.append('file', file);
    const res = await apiClient.post<ApiResponse<AttachmentItem>>(
      `/workspaces/${workspaceId}/attachments`,
      formData,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    );
    return res.data.data;
  },
  downloadAttachment: async (workspaceId: number, attachment: AttachmentItem): Promise<void> => {
    const res = await apiClient.get(
      `/workspaces/${workspaceId}/attachments/${attachment.id}/download`,
      { responseType: 'blob' }
    );
    const blobUrl = URL.createObjectURL(res.data);
    const anchor = document.createElement('a');
    anchor.href = blobUrl;
    anchor.download = attachment.originalFilename;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
    URL.revokeObjectURL(blobUrl);
  },
  deleteAttachment: async (workspaceId: number, attachmentId: number): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/attachments/${attachmentId}`);
  },
  listActivities: async (workspaceId: number): Promise<ActivityLog[]> => {
    const res = await apiClient.get<ApiResponse<ActivityLog[]>>(
      `/workspaces/${workspaceId}/activities`,
      { params: { limit: 40 } }
    );
    return res.data.data;
  },
  sendPresenceHeartbeat: async (workspaceId: number, pageId: number): Promise<EditorPresence[]> => {
    const res = await apiClient.post<ApiResponse<EditorPresence[]>>(
      `/workspaces/${workspaceId}/pages/${pageId}/presence/heartbeat`
    );
    return res.data.data;
  },
  leavePresence: async (workspaceId: number, pageId: number): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/pages/${pageId}/presence`);
  },
  subscribeEvents: (
    workspaceId: number,
    onEvent: (eventName: string, payload: unknown) => void
  ): (() => void) => {
    let closed = false;
    let attempt = 0;
    let activeController: AbortController | null = null;
    let retryTimer: ReturnType<typeof setTimeout> | null = null;

    const scheduleReconnect = () => {
      if (closed) {
        return;
      }
      const delayMs = Math.min(30_000, 1_000 * Math.pow(2, attempt));
      attempt = Math.min(attempt + 1, 5);
      retryTimer = setTimeout(() => {
        void startStream();
      }, delayMs);
    };

    const startStream = async () => {
      if (closed) {
        return;
      }
      const controller = new AbortController();
      activeController = controller;
      const token = tokenStorage.getAccessToken();

      try {
        const response = await fetch(`/api/v1/workspaces/${workspaceId}/events/stream`, {
          headers: token ? { Authorization: `Bearer ${token}` } : {},
          signal: controller.signal,
        });
        if (response.status === 401) {
          const refreshed = await refreshAccessToken();
          if (refreshed && !closed) {
            scheduleReconnect();
          }
          return;
        }
        if (!response.ok || !response.body) {
          scheduleReconnect();
          return;
        }

        attempt = 0;
        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';

        while (!closed) {
          const { done, value } = await reader.read();
          if (done) {
            break;
          }
          buffer += decoder.decode(value, { stream: true });
          const frames = buffer.split('\n\n');
          buffer = frames.pop() ?? '';
          for (const frame of frames) {
            let eventName = 'message';
            let dataLine = '';
            for (const line of frame.split('\n')) {
              if (line.startsWith('event:')) {
                eventName = line.slice(6).trim();
              } else if (line.startsWith('data:')) {
                dataLine += line.slice(5).trim();
              }
            }
            if (dataLine) {
              try {
                onEvent(eventName, JSON.parse(dataLine));
              } catch {
                // Ignore non-JSON heartbeat frames
              }
            }
          }
        }
        scheduleReconnect();
      } catch {
        if (!closed) {
          scheduleReconnect();
        }
      }
    };

    void startStream();
    return () => {
      closed = true;
      if (retryTimer) {
        clearTimeout(retryTimer);
      }
      activeController?.abort();
    };
  },

  // Task Enhancements
  getMyTasks: async (workspaceId: number): Promise<MyTaskItem[]> => {
    const res = await apiClient.get<ApiResponse<MyTaskItem[]>>(`/workspaces/${workspaceId}/my-tasks`);
    return res.data.data;
  },
  getProjectTaskOverviews: async (workspaceId: number, projectId: number): Promise<IssueTaskOverview[]> => {
    const res = await apiClient.get<ApiResponse<IssueTaskOverview[]>>(
      `/workspaces/${workspaceId}/projects/${projectId}/task-overviews`
    );
    return res.data.data;
  },
  getIssueTaskPanel: async (
    workspaceId: number,
    projectId: number,
    issueId: number
  ): Promise<IssueTaskPanel> => {
    const res = await apiClient.get<ApiResponse<IssueTaskPanel>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/task-panel`
    );
    return res.data.data;
  },
  listLabels: async (workspaceId: number, projectId: number): Promise<LabelItem[]> => {
    const res = await apiClient.get<ApiResponse<LabelItem[]>>(
      `/workspaces/${workspaceId}/projects/${projectId}/labels`
    );
    return res.data.data;
  },
  createLabel: async (
    workspaceId: number,
    projectId: number,
    payload: { name: string; color?: string }
  ): Promise<LabelItem> => {
    const res = await apiClient.post<ApiResponse<LabelItem>>(
      `/workspaces/${workspaceId}/projects/${projectId}/labels`,
      payload
    );
    return res.data.data;
  },
  attachLabel: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    labelId: number
  ): Promise<void> => {
    await apiClient.post(`/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/labels/${labelId}`);
  },
  detachLabel: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    labelId: number
  ): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/labels/${labelId}`);
  },
  addChecklistItem: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    title: string
  ): Promise<ChecklistItem> => {
    const res = await apiClient.post<ApiResponse<ChecklistItem>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/checklists`,
      { title }
    );
    return res.data.data;
  },
  toggleChecklistItem: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    itemId: number
  ): Promise<ChecklistItem> => {
    const res = await apiClient.patch<ApiResponse<ChecklistItem>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/checklists/${itemId}/toggle`
    );
    return res.data.data;
  },
  deleteChecklistItem: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    itemId: number
  ): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/checklists/${itemId}`);
  },
  addIssueRelation: async (
    workspaceId: number,
    projectId: number,
    issueId: number,
    targetIssueId: number,
    relationType: IssueRelationType
  ): Promise<IssueRelationItem[]> => {
    const res = await apiClient.post<ApiResponse<IssueRelationItem[]>>(
      `/workspaces/${workspaceId}/projects/${projectId}/issues/${issueId}/relations`,
      { targetIssueId, relationType }
    );
    return res.data.data;
  },
  removeIssueRelation: async (workspaceId: number, relationId: number): Promise<void> => {
    await apiClient.delete(`/workspaces/${workspaceId}/relations/${relationId}`);
  },

  // GitHub Integration
  listGithubIntegrations: async (workspaceId: number): Promise<GithubIntegration[]> => {
    const res = await apiClient.get<ApiResponse<GithubIntegration[]>>(
      `/workspaces/${workspaceId}/github/integrations`
    );
    return res.data.data;
  },
  createGithubIntegration: async (
    workspaceId: number,
    payload: { name: string; githubOwner: string; accessToken: string; webhookSecret: string }
  ): Promise<GithubIntegration> => {
    const res = await apiClient.post<ApiResponse<GithubIntegration>>(
      `/workspaces/${workspaceId}/github/integrations`,
      payload
    );
    return res.data.data;
  },
  listGithubBindings: async (workspaceId: number): Promise<GithubRepoBinding[]> => {
    const res = await apiClient.get<ApiResponse<GithubRepoBinding[]>>(
      `/workspaces/${workspaceId}/github/bindings`
    );
    return res.data.data;
  },
  bindGithubRepo: async (
    workspaceId: number,
    payload: {
      integrationId: number;
      projectId: number;
      repoFullName: string;
      defaultBranch?: string;
      autoTransition: boolean;
    }
  ): Promise<GithubRepoBinding> => {
    const res = await apiClient.post<ApiResponse<GithubRepoBinding>>(
      `/workspaces/${workspaceId}/github/bindings`,
      payload
    );
    return res.data.data;
  },
  getIssueDevPanel: async (workspaceId: number, issueId: number): Promise<IssueDevPanel> => {
    const res = await apiClient.get<ApiResponse<IssueDevPanel>>(
      `/workspaces/${workspaceId}/github/issues/${issueId}/dev-panel`
    );
    return res.data.data;
  },
  createIssueBranch: async (
    workspaceId: number,
    issueId: number,
    payload: { repoBindingId: number; baseBranch?: string; branchName?: string; createRemoteOnGithub: boolean }
  ): Promise<GithubBranchLink> => {
    const res = await apiClient.post<ApiResponse<GithubBranchLink>>(
      `/workspaces/${workspaceId}/github/issues/${issueId}/branches`,
      payload
    );
    return res.data.data;
  },
  simulateGithubWebhook: async (
    workspaceId: number,
    bindingId: number,
    payload: { scenario: string; issueKey: string; prTitle?: string; authorLogin?: string; commentBody?: string }
  ): Promise<WebhookProcessResult> => {
    const res = await apiClient.post<ApiResponse<WebhookProcessResult>>(
      `/workspaces/${workspaceId}/github/bindings/${bindingId}/simulate`,
      payload
    );
    return res.data.data;
  },
  generateReleaseNotes: async (
    workspaceId: number,
    payload: { spaceId: number; sprintId: number; customTitle?: string }
  ): Promise<PageDetail> => {
    const res = await apiClient.post<ApiResponse<PageDetail>>(
      `/workspaces/${workspaceId}/github/release-notes`,
      payload
    );
    return res.data.data;
  },

  // Dashboard, WBS Gantt & Persistent Notifications
  getDashboard: async (workspaceId: number, projectId?: number | null): Promise<DashboardSummary> => {
    const res = await apiClient.get<ApiResponse<DashboardSummary>>(
      `/workspaces/${workspaceId}/dashboard`,
      { params: projectId ? { projectId } : undefined }
    );
    return res.data.data;
  },
  getWbsGantt: async (workspaceId: number, projectId?: number | null): Promise<WbsGanttItem[]> => {
    const res = await apiClient.get<ApiResponse<WbsGanttItem[]>>(
      `/workspaces/${workspaceId}/wbs-gantt`,
      { params: projectId ? { projectId } : undefined }
    );
    return res.data.data;
  },
  listNotifications: async (workspaceId: number): Promise<NotificationSummary> => {
    const res = await apiClient.get<ApiResponse<NotificationSummary>>(
      `/workspaces/${workspaceId}/notifications`
    );
    return res.data.data;
  },
  markNotificationRead: async (
    workspaceId: number,
    notificationId: number
  ): Promise<NotificationItem> => {
    const res = await apiClient.patch<ApiResponse<NotificationItem>>(
      `/workspaces/${workspaceId}/notifications/${notificationId}/read`
    );
    return res.data.data;
  },
  markAllNotificationsRead: async (workspaceId: number): Promise<void> => {
    await apiClient.patch(`/workspaces/${workspaceId}/notifications/read-all`);
  },
};
