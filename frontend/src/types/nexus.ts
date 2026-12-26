export type WorkspaceRole = 'ADMIN' | 'MEMBER' | 'VIEWER';
export type StatusCategory = 'TODO' | 'IN_PROGRESS' | 'DONE';
export type SprintState = 'PLANNED' | 'ACTIVE' | 'CLOSED';
export type IssueType = 'EPIC' | 'STORY' | 'TASK' | 'BUG' | 'SUBTASK';
export type IssuePriority = 'HIGHEST' | 'HIGH' | 'MEDIUM' | 'LOW' | 'LOWEST';
export type PagePermissionType = 'VIEW' | 'EDIT';
export type EntityType = 'PAGE' | 'ISSUE';
export type LinkType = 'EMBED' | 'MENTION' | 'DERIVED_FROM' | 'RELATES_TO';
export type IssueRelationType = 'BLOCKS' | 'RELATES_TO' | 'DUPLICATES';

export interface ApiErrorDetail {
  code: string;
  message: string;
  details?: Record<string, unknown>;
}

export interface ApiResponse<T> {
  success: boolean;
  data: T;
  error?: ApiErrorDetail;
  timestamp: string;
}

export interface UserProfile {
  id: number;
  email: string;
  displayName: string;
  avatarColor: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  user: UserProfile;
}

export interface WorkspaceSummary {
  id: number;
  slug: string;
  name: string;
  description: string | null;
  myRole: WorkspaceRole;
  memberCount: number;
  createdAt: string;
}

export interface WorkspaceMember {
  memberId: number;
  userId: number;
  email: string;
  displayName: string;
  avatarColor: string;
  role: WorkspaceRole;
  joinedAt: string;
}

export interface WorkflowStatus {
  id: number;
  name: string;
  category: StatusCategory;
  sortOrder: number;
  color: string;
}

export interface Project {
  id: number;
  workspaceId: number;
  projectKey: string;
  name: string;
  description: string | null;
  leadUserId: number;
  statuses: WorkflowStatus[];
  createdAt: string;
}

export interface Sprint {
  id: number;
  projectId: number;
  name: string;
  goal: string | null;
  state: SprintState;
  startDate: string | null;
  endDate: string | null;
}

export interface IssueSummary {
  id: number;
  workspaceId: number;
  projectId: number;
  issueKey: string;
  issueType: IssueType;
  priority: IssuePriority;
  statusId: number;
  statusName: string;
  statusCategory: StatusCategory;
  statusColor: string;
  sprintId: number | null;
  sprintName: string | null;
  parentIssueId: number | null;
  title: string;
  descriptionText: string | null;
  reporterId: number;
  reporterName: string;
  assigneeId: number | null;
  assigneeName: string | null;
  assigneeAvatarColor: string | null;
  storyPoints: number | null;
  rankKey: string;
  commentCount: number;
  version: number;
  updatedAt: string;
}

export interface IssueComment {
  id: number;
  issueId: number;
  parentCommentId: number | null;
  authorId: number;
  authorName: string;
  authorAvatarColor: string;
  body: string;
  edited: boolean;
  deleted: boolean;
  externalSource: string | null;
  externalAuthorName: string | null;
  createdAt: string;
  updatedAt: string;
  replies: IssueComment[];
}

export interface IssueWatcher {
  userId: number;
  displayName: string;
  email: string;
  avatarColor: string;
  addedAt: string;
}

export interface WatcherSummary {
  watching: boolean;
  watchers: IssueWatcher[];
}

export interface Space {
  id: number;
  workspaceId: number;
  spaceKey: string;
  name: string;
  description: string | null;
  ownerId: number;
  createdAt: string;
}

export interface PageTreeItem {
  id: number;
  parentId: number | null;
  title: string;
  rankKey: string;
  versionNo: number;
  restricted: boolean;
  updatedAt: string;
}

export interface PageBreadcrumb {
  id: number;
  title: string;
  depth: number;
}

export interface PageDetail {
  id: number;
  workspaceId: number;
  spaceId: number;
  parentId: number | null;
  title: string;
  contentJson: string;
  plainText: string;
  rankKey: string;
  versionNo: number;
  createdBy: number;
  createdByName: string;
  updatedBy: number;
  updatedByName: string;
  createdAt: string;
  updatedAt: string;
}

export interface PageVersion {
  id: number;
  pageId: number;
  versionNo: number;
  title: string;
  contentJson: string;
  changeSummary: string | null;
  createdBy: number;
  createdByName: string;
  createdAt: string;
}

export interface PageDraft {
  pageId: number;
  title: string;
  contentJson: string;
  updatedAt: string;
}

export interface PagePermission {
  id: number;
  pageId: number;
  userId: number;
  displayName: string;
  email: string;
  permissionType: PagePermissionType;
}

export interface BacklinkPage {
  pageId: number;
  spaceId: number;
  spaceKey: string;
  spaceName: string;
  pageTitle: string;
  linkType: LinkType;
  updatedAt: string;
}

export interface UnifiedSearchResult {
  resultType: 'ISSUE' | 'PAGE';
  id: number;
  containerId: number;
  code: string;
  title: string;
  snippet: string;
  statusLabel: string;
  updatedAt: string;
}

export interface AttachmentItem {
  id: number;
  entityType: EntityType;
  entityId: number;
  originalFilename: string;
  contentType: string;
  fileSize: number;
  uploadedBy: number;
  uploadedByName: string;
  createdAt: string;
}

export interface ActivityLog {
  id: number;
  actorId: number;
  actorName: string;
  entityType: EntityType;
  entityId: number;
  entityLabel: string;
  actionType: string;
  detail: string;
  createdAt: string;
}

export interface EditorPresence {
  pageId: number;
  userId: number;
  displayName: string;
  lastSeenAt: string;
}

export interface LabelItem {
  id: number;
  name: string;
  color: string;
}

export interface ChecklistItem {
  id: number;
  issueId: number;
  title: string;
  completed: boolean;
  sortOrder: number;
}

export interface SubtaskItem {
  id: number;
  issueKey: string;
  issueType: IssueType;
  priority: IssuePriority;
  statusId: number;
  statusName: string;
  statusCategory: StatusCategory;
  statusColor: string;
  title: string;
  assigneeName: string | null;
}

export interface IssueRelationItem {
  id: number;
  relationType: IssueRelationType;
  direction: 'OUTGOING' | 'INCOMING';
  relatedIssueId: number;
  relatedIssueKey: string;
  relatedTitle: string;
  relatedStatusCategory: StatusCategory;
  relatedStatusName: string;
  relatedStatusColor: string;
}

export interface IssueTaskOverview {
  issueId: number;
  startDate: string | null;
  dueDate: string | null;
  subtaskTotal: number;
  subtaskDone: number;
  checklistTotal: number;
  checklistDone: number;
  openBlockerCount: number;
  labels: LabelItem[];
}

export interface IssueTaskPanel {
  issueId: number;
  parentIssueId: number | null;
  startDate: string | null;
  dueDate: string | null;
  labels: LabelItem[];
  checklists: ChecklistItem[];
  subtasks: SubtaskItem[];
  relations: IssueRelationItem[];
}

export interface MyTaskItem {
  id: number;
  projectId: number;
  projectKey: string;
  issueKey: string;
  issueType: IssueType;
  priority: IssuePriority;
  statusId: number;
  statusName: string;
  statusCategory: StatusCategory;
  statusColor: string;
  title: string;
  startDate: string | null;
  dueDate: string | null;
  overdue: boolean;
  checklistTotal: number;
  checklistDone: number;
  openBlockerCount: number;
  labels: LabelItem[];
}

export interface GithubIntegration {
  id: number;
  workspaceId: number;
  name: string;
  githubOwner: string;
  tokenMasked: string;
  secretMasked: string;
  createdAt: string;
}

export interface GithubRepoBinding {
  id: number;
  workspaceId: number;
  integrationId: number;
  projectId: number;
  projectKey: string;
  repoFullName: string;
  defaultBranch: string;
  autoTransition: boolean;
  inProgressStatusId: number | null;
  reviewStatusId: number | null;
  doneStatusId: number | null;
  webhookEndpointPath: string;
  createdAt: string;
}

export interface GithubBranchLink {
  id: number;
  repoBindingId: number;
  repoFullName: string;
  branchName: string;
  htmlUrl: string;
  createdAt: string;
}

export interface GithubCommitLink {
  id: number;
  repoBindingId: number;
  repoFullName: string;
  commitSha: string;
  message: string;
  authorName: string;
  htmlUrl: string;
  committedAt: string;
}

export interface GithubPullRequest {
  id: number;
  repoBindingId: number;
  repoFullName: string;
  prNumber: number;
  title: string;
  state: string;
  draft: boolean;
  merged: boolean;
  headBranch: string;
  baseBranch: string;
  authorLogin: string;
  htmlUrl: string;
  checkStatus: string;
  updatedAt: string;
}

export interface IssueDevPanel {
  issueId: number;
  branches: GithubBranchLink[];
  pullRequests: GithubPullRequest[];
  commits: GithubCommitLink[];
}

export interface WebhookProcessResult {
  accepted: boolean;
  duplicate: boolean;
  linkedIssueCount: number;
  summary: string;
}

export interface NotificationItem {
  id: number;
  workspaceId: number;
  actorId: number;
  actorName: string;
  issueId: number;
  issueKey: string;
  issueTitle: string;
  commentId: number | null;
  notificationType: string;
  message: string;
  read: boolean;
  createdAt: string;
}

export interface NotificationSummary {
  unreadCount: number;
  notifications: NotificationItem[];
}

export interface AssigneeStat {
  userId: number | null;
  displayName: string;
  avatarColor: string;
  count: number;
  openCount: number;
  doneCount: number;
  percentage: number;
}

export interface StatusStat {
  category: StatusCategory;
  statusName: string;
  color: string;
  count: number;
  percentage: number;
}

export interface ResolutionTrendPoint {
  date: string;
  resolvedCount: number;
  avgResolutionDays: number;
}

export interface DashboardIssueItem {
  id: number;
  projectId: number;
  projectKey: string;
  projectName: string;
  issueKey: string;
  issueType: IssueType;
  priority: IssuePriority;
  statusId: number;
  statusName: string;
  statusCategory: StatusCategory;
  statusColor: string;
  sprintName: string | null;
  parentIssueId: number | null;
  title: string;
  reporterId: number;
  reporterName: string;
  assigneeId: number | null;
  assigneeName: string | null;
  assigneeAvatarColor: string | null;
  startDate: string | null;
  dueDate: string | null;
  progressPercent: number;
  subtaskTotal: number;
  subtaskDone: number;
  checklistTotal: number;
  checklistDone: number;
  openBlockerCount: number;
  commentCount: number;
  watching: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface DashboardSummary {
  totalCount: number;
  openCount: number;
  inProgressCount: number;
  doneCount: number;
  overdueCount: number;
  assigneeStats: AssigneeStat[];
  statusStats: StatusStat[];
  resolutionTrend: ResolutionTrendPoint[];
  assignedToMe: DashboardIssueItem[];
  inProgressByMe: DashboardIssueItem[];
  watchedIssues: DashboardIssueItem[];
  allIssues: DashboardIssueItem[];
}

export interface WbsGanttItem {
  id: number;
  projectId: number;
  projectKey: string;
  projectName: string;
  issueKey: string;
  issueType: IssueType;
  priority: IssuePriority;
  statusId: number;
  statusName: string;
  statusCategory: StatusCategory;
  statusColor: string;
  parentIssueId: number | null;
  title: string;
  reporterName: string;
  assigneeId: number | null;
  assigneeName: string | null;
  assigneeAvatarColor: string | null;
  startDate: string | null;
  dueDate: string | null;
  progressPercent: number;
  subtaskTotal: number;
  subtaskDone: number;
  checklistTotal: number;
  checklistDone: number;
  openBlockerCount: number;
  blockerIssueIds: number[];
  createdAt: string;
  updatedAt: string;
}

