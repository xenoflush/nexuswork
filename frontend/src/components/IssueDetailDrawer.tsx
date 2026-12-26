import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowUpDown,
  AtSign,
  Calendar,
  Check,
  CheckSquare,
  Copy,
  CornerDownRight,
  Download,
  ExternalLink,
  Eye,
  EyeOff,
  FileText,
  GitBranch,
  GitCommit,
  GitPullRequest,
  Link2,
  ListChecks,
  Maximize2,
  MessageSquare,
  Minimize2,
  Paperclip,
  Pencil,
  Plus,
  Send,
  ShieldAlert,
  Tag,
  Trash2,
  UploadCloud,
  UserCheck,
  X,
} from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import { extractErrorMessage } from '../api/client';
import type {
  AttachmentItem,
  BacklinkPage,
  GithubRepoBinding,
  IssueComment,
  IssueDevPanel,
  IssuePriority,
  IssueRelationType,
  IssueSummary,
  IssueTaskPanel,
  IssueType,
  LabelItem,
  Project,
  Sprint,
  WatcherSummary,
  WorkspaceMember,
} from '../types/nexus';

interface IssueDetailDrawerProps {
  workspaceId: number;
  issueKey: string | null;
  issueCreatedAt?: string | null;
  projects: Project[];
  members: WorkspaceMember[];
  githubBindings: GithubRepoBinding[];
  currentUserId?: number;
  currentUserRole?: string;
  onClose: () => void;
  onIssueUpdated: () => void;
  onOpenIssueKey: (issueKey: string) => void;
  onNavigateToPage: (spaceId: number, pageId: number) => void;
}

const extractAtQuery = (text: string): string | null => {
  const idx = text.lastIndexOf('@');
  if (idx < 0) {
    return null;
  }
  if (idx > 0 && !/\s/.test(text[idx - 1])) {
    return null;
  }
  const after = text.slice(idx + 1);
  if (after.length > 28 || after.includes('\n') || after.includes('  ')) {
    return null;
  }
  return after;
};

export const IssueDetailDrawer: React.FC<IssueDetailDrawerProps> = ({
  workspaceId,
  issueKey,
  issueCreatedAt,
  projects,
  members,
  githubBindings,
  currentUserId,
  currentUserRole,
  onClose,
  onIssueUpdated,
  onOpenIssueKey,
  onNavigateToPage,
}) => {
  const [wideMode, setWideMode] = useState(true);
  const [issue, setIssue] = useState<IssueSummary | null>(null);
  const [sprints, setSprints] = useState<Sprint[]>([]);
  const [projectIssues, setProjectIssues] = useState<IssueSummary[]>([]);
  const [projectLabels, setProjectLabels] = useState<LabelItem[]>([]);
  const [taskPanel, setTaskPanel] = useState<IssueTaskPanel | null>(null);
  const [devPanel, setDevPanel] = useState<IssueDevPanel | null>(null);
  const [comments, setComments] = useState<IssueComment[]>([]);
  const [commentOrder, setCommentOrder] = useState<'ASC' | 'DESC'>('ASC');
  const [watcherSummary, setWatcherSummary] = useState<WatcherSummary | null>(null);
  const [backlinks, setBacklinks] = useState<BacklinkPage[]>([]);
  const [attachments, setAttachments] = useState<AttachmentItem[]>([]);

  const [title, setTitle] = useState('');
  const [descriptionText, setDescriptionText] = useState('');
  const [startDate, setStartDate] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [commentBody, setCommentBody] = useState('');
  const [commentMentionedIds, setCommentMentionedIds] = useState<number[]>([]);
  const [shareToGithub, setShareToGithub] = useState(false);
  const [replyToCommentId, setReplyToCommentId] = useState<number | null>(null);
  const [replyBody, setReplyBody] = useState('');
  const [replyMentionedIds, setReplyMentionedIds] = useState<number[]>([]);
  const [replyShareToGithub, setReplyShareToGithub] = useState(false);
  const [editingCommentId, setEditingCommentId] = useState<number | null>(null);
  const [editingBody, setEditingBody] = useState('');
  const [showRootMentionMenu, setShowRootMentionMenu] = useState(false);
  const [showReplyMentionMenu, setShowReplyMentionMenu] = useState(false);
  const [mentionHighlightIdx, setMentionHighlightIdx] = useState(0);

  const [isDraggingFile, setIsDraggingFile] = useState(false);
  const [newChecklistTitle, setNewChecklistTitle] = useState('');
  const [newSubtaskTitle, setNewSubtaskTitle] = useState('');
  const [newLabelName, setNewLabelName] = useState('');
  const [relationTargetId, setRelationTargetId] = useState('');
  const [relationType, setRelationType] = useState<IssueRelationType>('BLOCKS');
  const [copiedBranch, setCopiedBranch] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const commentInputRef = useRef<HTMLInputElement | null>(null);
  const replyInputRef = useRef<HTMLInputElement | null>(null);

  const loadAll = async (key: string) => {
    try {
      setErrorMsg(null);
      const detail = await nexusApi.getIssueByKey(workspaceId, key);
      setIssue(detail);
      setTitle(detail.title);
      setDescriptionText(detail.descriptionText ?? '');

      const [projectSprints, allProjIssues, labels, panel, ghPanel, cmt, watchers, links, files] =
        await Promise.all([
          nexusApi.listSprints(workspaceId, detail.projectId),
          nexusApi.listIssues(workspaceId, detail.projectId),
          nexusApi.listLabels(workspaceId, detail.projectId),
          nexusApi.getIssueTaskPanel(workspaceId, detail.projectId, detail.id),
          nexusApi.getIssueDevPanel(workspaceId, detail.id),
          nexusApi.listComments(workspaceId, detail.projectId, detail.id),
          nexusApi.listWatchers(workspaceId, detail.projectId, detail.id),
          nexusApi.getIssueBacklinks(workspaceId, detail.id),
          nexusApi.listAttachments(workspaceId, 'ISSUE', detail.id),
        ]);

      setSprints(projectSprints);
      setProjectIssues(allProjIssues);
      setProjectLabels(labels);
      setTaskPanel(panel);
      setStartDate(panel.startDate ?? '');
      setDueDate(panel.dueDate ?? '');
      setDevPanel(ghPanel);
      setComments(cmt);
      setWatcherSummary(watchers);
      setBacklinks(links);
      setAttachments(files);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  useEffect(() => {
    setReplyToCommentId(null);
    setReplyBody('');
    setReplyMentionedIds([]);
    setReplyShareToGithub(false);
    setEditingCommentId(null);
    setEditingBody('');
    setCommentBody('');
    setCommentMentionedIds([]);
    setShareToGithub(false);
    setShowRootMentionMenu(false);
    setShowReplyMentionMenu(false);
    setMentionHighlightIdx(0);
    if (issueKey) {
      void loadAll(issueKey);
    } else {
      setIssue(null);
      setTaskPanel(null);
      setDevPanel(null);
      setWatcherSummary(null);
    }
  }, [issueKey, workspaceId]);

  useEffect(() => {
    if (!issueKey) {
      return;
    }
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        if (showRootMentionMenu || showReplyMentionMenu) {
          setShowRootMentionMenu(false);
          setShowReplyMentionMenu(false);
          return;
        }
        onClose();
        return;
      }
      const target = e.target as HTMLElement | null;
      const tag = target?.tagName ?? '';
      if (
        tag === 'INPUT' ||
        tag === 'TEXTAREA' ||
        tag === 'SELECT' ||
        target?.isContentEditable
      ) {
        return;
      }
      if (e.key.toLowerCase() === 'm' && !e.ctrlKey && !e.metaKey && !e.altKey) {
        e.preventDefault();
        commentInputRef.current?.focus();
        commentInputRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [issueKey, showRootMentionMenu, showReplyMentionMenu, onClose]);

  const sortedMemberNames = useMemo(
    () => [...members].sort((a, b) => b.displayName.length - a.displayName.length),
    [members]
  );

  const displayedComments = useMemo(() => {
    if (commentOrder === 'ASC') {
      return comments;
    }
    return [...comments].reverse();
  }, [comments, commentOrder]);

  if (!issueKey || !issue) {
    return null;
  }

  const statuses = projects.find((p) => p.id === issue.projectId)?.statuses ?? [];
  const projectBindings = githubBindings.filter((b) => b.projectId === issue.projectId);
  const openIncomingBlockers = (taskPanel?.relations ?? []).filter(
    (rel) =>
      rel.relationType === 'BLOCKS' &&
      rel.direction === 'INCOMING' &&
      rel.relatedStatusCategory !== 'DONE'
  );

  const handleSaveDetails = async () => {
    setSaving(true);
    setErrorMsg(null);
    try {
      const updated = await nexusApi.updateIssue(workspaceId, issue.projectId, issue.id, {
        title,
        descriptionText,
        issueType: issue.issueType,
        priority: issue.priority,
        assigneeId: issue.assigneeId,
        storyPoints: issue.storyPoints,
        sprintId: issue.sprintId,
        expectedVersion: issue.version,
        startDate: startDate || null,
        dueDate: dueDate || null,
        updateSchedule: true,
      });
      setIssue(updated);
      onIssueUpdated();
      await loadAll(updated.issueKey);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const handleQuickFieldChange = async (patch: {
    statusId?: number;
    issueType?: IssueType;
    priority?: IssuePriority;
    assigneeId?: number | null;
    sprintId?: number | null;
  }) => {
    try {
      setErrorMsg(null);
      let updated: IssueSummary;
      if (patch.statusId && patch.statusId !== issue.statusId) {
        updated = await nexusApi.moveIssue(workspaceId, issue.projectId, issue.id, {
          targetStatusId: patch.statusId,
        });
      } else {
        updated = await nexusApi.updateIssue(workspaceId, issue.projectId, issue.id, {
          issueType: patch.issueType ?? issue.issueType,
          priority: patch.priority ?? issue.priority,
          assigneeId: patch.assigneeId !== undefined ? patch.assigneeId : issue.assigneeId,
          sprintId: patch.sprintId !== undefined ? patch.sprintId : issue.sprintId,
          storyPoints: issue.storyPoints,
          expectedVersion: issue.version,
        });
      }
      setIssue(updated);
      if (patch.assigneeId !== undefined) {
        const refreshedWatchers = await nexusApi.listWatchers(workspaceId, issue.projectId, issue.id);
        setWatcherSummary(refreshedWatchers);
      }
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleReporterChange = async (reporterId: number) => {
    try {
      setErrorMsg(null);
      const updated = await nexusApi.updateReporter(workspaceId, issue.projectId, issue.id, reporterId);
      setIssue(updated);
      const refreshedWatchers = await nexusApi.listWatchers(workspaceId, issue.projectId, issue.id);
      setWatcherSummary(refreshedWatchers);
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleToggleWatch = async () => {
    try {
      setErrorMsg(null);
      const summary = await nexusApi.toggleWatch(workspaceId, issue.projectId, issue.id);
      setWatcherSummary(summary);
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleAddWatcher = async (targetUserId: number) => {
    if (!targetUserId) {
      return;
    }
    try {
      setErrorMsg(null);
      const summary = await nexusApi.addWatcher(workspaceId, issue.projectId, issue.id, targetUserId);
      setWatcherSummary(summary);
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleRemoveWatcher = async (targetUserId: number) => {
    try {
      setErrorMsg(null);
      const summary = await nexusApi.removeWatcher(workspaceId, issue.projectId, issue.id, targetUserId);
      setWatcherSummary(summary);
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const getMentionCandidates = (text: string): WorkspaceMember[] => {
    const queryRaw = extractAtQuery(text);
    const query = (queryRaw ?? '').trim().toLowerCase();
    if (!query) {
      return members;
    }
    return members.filter(
      (m) =>
        m.displayName.toLowerCase().includes(query) || m.email.toLowerCase().includes(query)
    );
  };

  const filterConfirmedMentionIds = (text: string, candidateIds: number[]): number[] => {
    const confirmed = new Set<number>(candidateIds);
    for (const m of members) {
      if (text.includes(`@${m.displayName}`)) {
        confirmed.add(m.userId);
      }
    }
    return Array.from(confirmed).filter((uid) => {
      const member = members.find((m) => m.userId === uid);
      return member ? text.includes(`@${member.displayName}`) : false;
    });
  };

  const handleCommentInputChange = (value: string, target: 'root' | 'reply') => {
    const atQuery = extractAtQuery(value);
    const openMenu = atQuery !== null;
    setMentionHighlightIdx(0);
    if (target === 'root') {
      setCommentBody(value);
      setShowRootMentionMenu(openMenu);
    } else {
      setReplyBody(value);
      setShowReplyMentionMenu(openMenu);
    }
  };

  const handleSelectMention = (member: WorkspaceMember, target: 'root' | 'reply') => {
    const replaceTrailingMention = (raw: string): string => {
      const idx = raw.lastIndexOf('@');
      if (idx >= 0 && extractAtQuery(raw) !== null) {
        return `${raw.slice(0, idx)}@${member.displayName} `;
      }
      const needsSpace = raw.length > 0 && !raw.endsWith(' ');
      return `${raw}${needsSpace ? ' ' : ''}@${member.displayName} `;
    };

    if (target === 'root') {
      setCommentBody((prev) => replaceTrailingMention(prev));
      setCommentMentionedIds((prev) =>
        prev.includes(member.userId) ? prev : [...prev, member.userId]
      );
      setShowRootMentionMenu(false);
      commentInputRef.current?.focus();
    } else {
      setReplyBody((prev) => replaceTrailingMention(prev));
      setReplyMentionedIds((prev) =>
        prev.includes(member.userId) ? prev : [...prev, member.userId]
      );
      setShowReplyMentionMenu(false);
      replyInputRef.current?.focus();
    }
    setMentionHighlightIdx(0);
  };

  const handleMentionKeyDown = (
    e: React.KeyboardEvent<HTMLInputElement>,
    target: 'root' | 'reply'
  ) => {
    const isMenuOpen = target === 'root' ? showRootMentionMenu : showReplyMentionMenu;
    const text = target === 'root' ? commentBody : replyBody;
    const candidates = isMenuOpen ? getMentionCandidates(text) : [];
    if (!isMenuOpen || candidates.length === 0) {
      return;
    }
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setMentionHighlightIdx((idx) => (idx + 1) % candidates.length);
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setMentionHighlightIdx((idx) => (idx - 1 + candidates.length) % candidates.length);
    } else if (e.key === 'Enter' || e.key === 'Tab') {
      e.preventDefault();
      const chosen = candidates[mentionHighlightIdx % candidates.length];
      if (chosen) {
        handleSelectMention(chosen, target);
      }
    } else if (e.key === 'Escape') {
      e.preventDefault();
      setShowRootMentionMenu(false);
      setShowReplyMentionMenu(false);
    }
  };

  const handleAddComment = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = commentBody.trim();
    if (!trimmed) {
      return;
    }
    try {
      setErrorMsg(null);
      await nexusApi.addComment(workspaceId, issue.projectId, issue.id, {
        body: trimmed,
        parentCommentId: null,
        shareToGithub,
        mentionedUserIds: filterConfirmedMentionIds(trimmed, commentMentionedIds),
      });
      const updatedComments = await nexusApi.listComments(workspaceId, issue.projectId, issue.id);
      setComments(updatedComments);
      setCommentBody('');
      setCommentMentionedIds([]);
      setShareToGithub(false);
      setShowRootMentionMenu(false);
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleAddReply = async (e: React.FormEvent, parentCommentId: number) => {
    e.preventDefault();
    const trimmed = replyBody.trim();
    if (!trimmed) {
      return;
    }
    try {
      setErrorMsg(null);
      await nexusApi.addComment(workspaceId, issue.projectId, issue.id, {
        body: trimmed,
        parentCommentId,
        shareToGithub: replyShareToGithub,
        mentionedUserIds: filterConfirmedMentionIds(trimmed, replyMentionedIds),
      });
      const updatedComments = await nexusApi.listComments(workspaceId, issue.projectId, issue.id);
      setComments(updatedComments);
      setReplyToCommentId(null);
      setReplyBody('');
      setReplyMentionedIds([]);
      setReplyShareToGithub(false);
      setShowReplyMentionMenu(false);
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleSaveEditedComment = async (commentId: number) => {
    const trimmed = editingBody.trim();
    if (!trimmed) {
      return;
    }
    try {
      setErrorMsg(null);
      await nexusApi.updateComment(workspaceId, issue.projectId, issue.id, commentId, trimmed);
      const updatedComments = await nexusApi.listComments(workspaceId, issue.projectId, issue.id);
      setComments(updatedComments);
      setEditingCommentId(null);
      setEditingBody('');
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleDeleteComment = async (commentId: number) => {
    try {
      setErrorMsg(null);
      await nexusApi.deleteComment(workspaceId, issue.projectId, issue.id, commentId);
      const updatedComments = await nexusApi.listComments(workspaceId, issue.projectId, issue.id);
      setComments(updatedComments);
      if (editingCommentId === commentId) {
        setEditingCommentId(null);
        setEditingBody('');
      }
      if (replyToCommentId === commentId) {
        setReplyToCommentId(null);
        setReplyBody('');
      }
      onIssueUpdated();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const uploadSingleFile = async (file: File) => {
    if (attachments.length >= 5) {
      setErrorMsg('태스크 하나당 첨부파일은 최대 5개까지 등록할 수 있습니다.');
      return;
    }
    try {
      setErrorMsg(null);
      const added = await nexusApi.uploadAttachment(workspaceId, 'ISSUE', issue.id, file);
      setAttachments((prev) => [added, ...prev]);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleUploadFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) {
      return;
    }
    try {
      await uploadSingleFile(file);
    } finally {
      e.target.value = '';
    }
  };

  const handleDropFile = async (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    setIsDraggingFile(false);
    const file = e.dataTransfer.files?.[0];
    if (file) {
      await uploadSingleFile(file);
    }
  };

  const handleDeleteAttachment = async (attachmentId: number) => {
    try {
      setErrorMsg(null);
      await nexusApi.deleteAttachment(workspaceId, attachmentId);
      setAttachments((prev) => prev.filter((item) => item.id !== attachmentId));
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const renderCommentBodyWithMentions = (bodyText: string): React.ReactNode => {
    if (!bodyText || sortedMemberNames.length === 0) {
      return bodyText;
    }
    const tokens = sortedMemberNames.map((m) => `@${m.displayName}`);
    const nodes: React.ReactNode[] = [];
    let cursor = 0;

    while (cursor < bodyText.length) {
      let bestIdx = -1;
      let bestToken = '';
      for (const token of tokens) {
        const foundIdx = bodyText.indexOf(token, cursor);
        if (foundIdx >= 0 && (bestIdx < 0 || foundIdx < bestIdx)) {
          bestIdx = foundIdx;
          bestToken = token;
        }
      }
      if (bestIdx < 0) {
        nodes.push(bodyText.slice(cursor));
        break;
      }
      if (bestIdx > cursor) {
        nodes.push(bodyText.slice(cursor, bestIdx));
      }
      nodes.push(
        <span
          key={`${bestIdx}-${bestToken}`}
          className="inline-block px-1.5 py-0.5 mx-0.5 rounded bg-blue-100 text-blue-800 font-semibold text-xs"
        >
          {bestToken}
        </span>
      );
      cursor = bestIdx + bestToken.length;
    }
    return nodes;
  };

  const canManageCommentDelete = (comment: IssueComment): boolean =>
    currentUserId === comment.authorId ||
    currentUserRole === 'ADMIN' ||
    currentUserRole === 'OWNER';

  const canEditComment = (comment: IssueComment): boolean =>
    !comment.deleted &&
    !comment.externalSource &&
    currentUserId === comment.authorId;

  const hasOpenPr = (devPanel?.pullRequests ?? []).some((pr) => pr.state === 'OPEN');
  const totalCommentCount = comments.reduce(
    (acc, item) => acc + 1 + (item.replies?.length ?? 0),
    0
  );
  const availableWatchersToAdd = members.filter(
    (m) => !(watcherSummary?.watchers ?? []).some((w) => w.userId === m.userId)
  );
  const currentProjectName = projects.find((p) => p.id === issue.projectId)?.name ?? 'Project';

  return (
    <div
      className={`fixed inset-0 z-40 flex bg-slate-900/50 ${
        wideMode ? 'items-center justify-center p-4' : 'justify-end'
      }`}
      onClick={onClose}
    >
      <div
        className={`bg-white shadow-2xl border border-slate-200 flex flex-col overflow-hidden ${
          wideMode
            ? 'w-full max-w-6xl h-[90vh] rounded-xl'
            : 'w-full max-w-2xl h-full border-l'
        }`}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex flex-wrap items-center justify-between gap-3 px-6 py-3.5 border-b border-slate-200 bg-slate-50">
          <div className="flex items-center gap-2 min-w-0">
            <span className="text-xs font-medium text-slate-500 truncate">{currentProjectName} /</span>
            <span className="font-mono text-xs font-bold px-2 py-0.5 rounded bg-blue-100 text-blue-700">
              {issue.issueKey}
            </span>
            <span className="text-xs text-slate-400">v{issue.version}</span>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => {
                commentInputRef.current?.focus();
                commentInputRef.current?.scrollIntoView({ behavior: 'smooth', block: 'center' });
              }}
              className="px-2.5 py-1 rounded border border-slate-200 bg-white hover:bg-slate-100 text-xs font-medium text-slate-700 flex items-center gap-1"
            >
              <MessageSquare className="w-3.5 h-3.5" />
              댓글 추가 (m)
            </button>
            {currentUserId && issue.assigneeId !== currentUserId && (
              <button
                type="button"
                onClick={() => void handleQuickFieldChange({ assigneeId: currentUserId })}
                className="px-2.5 py-1 rounded border border-blue-200 bg-blue-50 hover:bg-blue-100 text-xs font-medium text-blue-700 flex items-center gap-1"
              >
                <UserCheck className="w-3.5 h-3.5" />
                나에게 할당
              </button>
            )}
            <select
              value={issue.statusId}
              onChange={(e) => void handleQuickFieldChange({ statusId: Number(e.target.value) })}
              className="px-2.5 py-1 rounded text-xs font-bold text-white outline-none cursor-pointer"
              style={{ backgroundColor: issue.statusColor }}
            >
              {statuses.map((st) => (
                <option key={st.id} value={st.id} className="text-slate-900 bg-white">
                  {st.name}
                </option>
              ))}
            </select>
            {(currentUserId === issue.reporterId || currentUserRole === 'ADMIN') && (
              <button
                type="button"
                onClick={async () => {
                  const confirmed = window.confirm(`${issue.issueKey} 이슈를 보관(삭제)하시겠습니까?`);
                  if (!confirmed) {
                    return;
                  }
                  try {
                    setErrorMsg(null);
                    await nexusApi.archiveIssue(workspaceId, issue.projectId, issue.id);
                    onIssueUpdated();
                    onClose();
                  } catch (err) {
                    setErrorMsg(extractErrorMessage(err));
                  }
                }}
                className="p-1.5 rounded hover:bg-rose-50 text-slate-400 hover:text-rose-600 transition"
                title="이슈 보관(삭제)"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            )}
            <button
              type="button"
              onClick={() => setWideMode((prev) => !prev)}
              className="p-1.5 rounded hover:bg-slate-200 text-slate-500"
              title={wideMode ? '오른쪽 드로어로 축소' : '2컬럼 전체 뷰로 확대'}
            >
              {wideMode ? <Minimize2 className="w-4 h-4" /> : <Maximize2 className="w-4 h-4" />}
            </button>
            <button
              type="button"
              onClick={onClose}
              className="p-1.5 rounded hover:bg-slate-200 text-slate-500"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        </div>

        <div className="flex-1 overflow-y-auto p-6">
          {errorMsg && (
            <div className="mb-4 p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">
              {errorMsg}
            </div>
          )}

          {openIncomingBlockers.length > 0 && (
            <div className="mb-4 p-3 rounded-lg bg-amber-50 border border-amber-300 flex items-center gap-2 text-xs text-amber-900">
              <ShieldAlert className="w-4 h-4 text-amber-600 shrink-0" />
              <span>
                완료되지 않은 선행 블로킹 이슈 {openIncomingBlockers.length}건이 있습니다:{' '}
                {openIncomingBlockers.map((b) => b.relatedIssueKey).join(', ')}
              </span>
            </div>
          )}

          <div className={wideMode ? 'grid grid-cols-1 lg:grid-cols-12 gap-6 items-start' : 'space-y-6'}>
            <div className={wideMode ? 'lg:col-span-8 space-y-6' : 'space-y-6'}>
              <div className="space-y-3">
                <input
                  type="text"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  className="w-full text-xl font-bold text-slate-900 border border-transparent hover:border-slate-200 focus:border-blue-500 rounded-lg px-2 py-1 outline-none"
                />
                <textarea
                  rows={3}
                  value={descriptionText}
                  onChange={(e) => setDescriptionText(e.target.value)}
                  placeholder="클릭해서 설명 추가..."
                  className="w-full text-sm text-slate-700 border border-slate-200 rounded-lg p-3 outline-none focus:border-blue-500"
                />
                <div className="flex justify-end">
                  <button
                    type="button"
                    disabled={saving}
                    onClick={handleSaveDetails}
                    className="px-3.5 py-1.5 rounded-lg bg-gradient-to-r from-indigo-600 to-violet-600 text-white text-xs font-semibold hover:from-indigo-700 hover:to-violet-700 disabled:opacity-60"
                  >
                    {saving ? '저장 중...' : '제목/설명/일정 저장'}
                  </button>
                </div>
              </div>

              <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-3">
                <div className="text-xs font-bold text-slate-700">자세히</div>
                <div className="grid grid-cols-2 sm:grid-cols-3 gap-3 text-xs">
                  <div>
                    <label className="block text-slate-500 mb-1">유형</label>
                    <select
                      value={issue.issueType}
                      onChange={(e) =>
                        void handleQuickFieldChange({ issueType: e.target.value as IssueType })
                      }
                      className="w-full border border-slate-200 rounded-md px-2 py-1.5 bg-white"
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
                      value={issue.priority}
                      onChange={(e) =>
                        void handleQuickFieldChange({ priority: e.target.value as IssuePriority })
                      }
                      className="w-full border border-slate-200 rounded-md px-2 py-1.5 bg-white"
                    >
                      {(['HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST'] as IssuePriority[]).map(
                        (p) => (
                          <option key={p} value={p}>
                            {p}
                          </option>
                        )
                      )}
                    </select>
                  </div>
                  <div>
                    <label className="block text-slate-500 mb-1">스프린트</label>
                    <select
                      value={issue.sprintId ?? ''}
                      onChange={(e) =>
                        void handleQuickFieldChange({
                          sprintId: e.target.value ? Number(e.target.value) : null,
                        })
                      }
                      className="w-full border border-slate-200 rounded-md px-2 py-1.5 bg-white"
                    >
                      <option value="">백로그</option>
                      {sprints
                        .filter((sp) => sp.state !== 'CLOSED')
                        .map((sp) => (
                          <option key={sp.id} value={sp.id}>
                            {sp.name} ({sp.state})
                          </option>
                        ))}
                    </select>
                  </div>
                </div>

                <div className="space-y-1.5 pt-2 border-t border-slate-200">
                  <span className="flex items-center gap-1.5 text-xs font-semibold text-slate-700">
                    <Tag className="w-3.5 h-3.5 text-sky-600" />
                    라벨 ({taskPanel?.labels.length ?? 0})
                  </span>
                  <div className="flex flex-wrap gap-1.5">
                    {projectLabels.map((lbl) => {
                      const attached = (taskPanel?.labels ?? []).some((x) => x.id === lbl.id);
                      return (
                        <button
                          key={lbl.id}
                          type="button"
                          onClick={async () => {
                            if (attached) {
                              await nexusApi.detachLabel(workspaceId, issue.projectId, issue.id, lbl.id);
                            } else {
                              await nexusApi.attachLabel(workspaceId, issue.projectId, issue.id, lbl.id);
                            }
                            onIssueUpdated();
                            await loadAll(issue.issueKey);
                          }}
                          className={`text-xs px-2.5 py-1 rounded-full border transition ${
                            attached
                              ? 'text-white border-transparent'
                              : 'bg-white text-slate-600 border-slate-200 hover:bg-slate-100'
                          }`}
                          style={attached ? { backgroundColor: lbl.color } : undefined}
                        >
                          {attached ? '✓ ' : '+ '}
                          {lbl.name}
                        </button>
                      );
                    })}
                    <form
                      onSubmit={async (e) => {
                        e.preventDefault();
                        if (!newLabelName.trim()) {
                          return;
                        }
                        const created = await nexusApi.createLabel(workspaceId, issue.projectId, {
                          name: newLabelName.trim(),
                        });
                        await nexusApi.attachLabel(workspaceId, issue.projectId, issue.id, created.id);
                        setNewLabelName('');
                        onIssueUpdated();
                        await loadAll(issue.issueKey);
                      }}
                      className="flex items-center gap-1"
                    >
                      <input
                        type="text"
                        value={newLabelName}
                        onChange={(e) => setNewLabelName(e.target.value)}
                        placeholder="새 라벨..."
                        className="text-xs border border-slate-200 rounded-full px-2.5 py-1 w-24 bg-white outline-none focus:border-blue-500"
                      />
                    </form>
                  </div>
                </div>
              </div>

              <div className="space-y-2.5">
                <div className="flex items-center justify-between">
                  <span className="flex items-center gap-2 text-sm font-semibold text-slate-800">
                    <Paperclip className="w-4 h-4 text-slate-500" />
                    첨부 파일 ({attachments.length} / 5)
                  </span>
                </div>

                {attachments.length >= 5 ? (
                  <div className="px-4 py-3 rounded-lg border border-dashed border-slate-200 bg-slate-50 text-xs text-slate-400 text-center">
                    태스크당 최대 5개 파일이 등록되었습니다. 기존 파일을 삭제하면 새 파일을 첨부할 수 있습니다.
                  </div>
                ) : (
                  <div
                    onDragOver={(e) => {
                      e.preventDefault();
                      setIsDraggingFile(true);
                    }}
                    onDragLeave={() => setIsDraggingFile(false)}
                    onDrop={(e) => void handleDropFile(e)}
                    className={`px-4 py-3.5 rounded-lg border-2 border-dashed text-xs text-center transition ${
                      isDraggingFile
                        ? 'border-blue-500 bg-blue-50 text-blue-700'
                        : 'border-slate-300 bg-slate-50 text-slate-500'
                    }`}
                  >
                    <div className="flex items-center justify-center gap-2">
                      <UploadCloud className="w-4 h-4" />
                      <span>첨부할 파일을 끌어다 놓거나</span>
                      <label className="cursor-pointer font-semibold text-blue-600 hover:underline">
                        찾아보기
                        <input type="file" className="hidden" onChange={handleUploadFile} />
                      </label>
                    </div>
                  </div>
                )}

                {attachments.length > 0 && (
                  <div className="space-y-1.5">
                    {attachments.map((att) => (
                      <div
                        key={att.id}
                        className="flex items-center justify-between px-3 py-2 rounded-lg bg-slate-50 border border-slate-200 text-xs"
                      >
                        <span className="truncate text-slate-700 font-medium">
                          {att.originalFilename}
                        </span>
                        <div className="flex items-center gap-3 shrink-0 ml-2">
                          <button
                            type="button"
                            onClick={() => void nexusApi.downloadAttachment(workspaceId, att)}
                            className="flex items-center gap-1 text-blue-600 hover:underline"
                          >
                            <Download className="w-3.5 h-3.5" />
                            다운로드
                          </button>
                          <button
                            type="button"
                            onClick={() => void handleDeleteAttachment(att.id)}
                            className="flex items-center gap-1 text-red-600 hover:underline"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                            삭제
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="space-y-2.5">
                <div className="flex items-center gap-2 text-sm font-semibold text-slate-800">
                  <CheckSquare className="w-4 h-4 text-indigo-600" />
                  부작업 (Subtasks · {taskPanel?.subtasks.length ?? 0})
                </div>
                {(taskPanel?.subtasks ?? []).length > 0 && (
                  <div className="border border-slate-200 rounded-lg overflow-hidden">
                    <table className="w-full text-xs text-left border-collapse">
                      <thead>
                        <tr className="bg-slate-50 border-b border-slate-200 text-slate-500">
                          <th className="py-1.5 px-2.5 w-8">#</th>
                          <th className="py-1.5 px-2 w-24">키</th>
                          <th className="py-1.5 px-2">제목</th>
                          <th className="py-1.5 px-2 w-20">상태</th>
                          <th className="py-1.5 px-2.5 w-24">담당자</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {taskPanel?.subtasks.map((sub, idx) => (
                          <tr
                            key={sub.id}
                            onClick={() => onOpenIssueKey(sub.issueKey)}
                            className="hover:bg-blue-50/50 cursor-pointer"
                          >
                            <td className="py-2 px-2.5 text-slate-400">{idx + 1}.</td>
                            <td className="py-2 px-2 font-mono font-semibold text-blue-700">
                              {sub.issueKey}
                            </td>
                            <td className="py-2 px-2 text-slate-800 font-medium truncate max-w-[260px]">
                              {sub.title}
                            </td>
                            <td className="py-2 px-2">
                              <span
                                className="px-2 py-0.5 rounded text-white text-[10px] font-semibold"
                                style={{ backgroundColor: sub.statusColor }}
                              >
                                {sub.statusName}
                              </span>
                            </td>
                            <td className="py-2 px-2.5 text-slate-600 truncate">
                              {sub.assigneeName ?? '미배정'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
                <form
                  onSubmit={async (e) => {
                    e.preventDefault();
                    if (!newSubtaskTitle.trim()) {
                      return;
                    }
                    await nexusApi.createIssue(workspaceId, issue.projectId, {
                      title: newSubtaskTitle.trim(),
                      issueType: 'SUBTASK',
                      parentIssueId: issue.id,
                      sprintId: issue.sprintId,
                    });
                    setNewSubtaskTitle('');
                    onIssueUpdated();
                    await loadAll(issue.issueKey);
                  }}
                  className="flex gap-2"
                >
                  <input
                    type="text"
                    value={newSubtaskTitle}
                    onChange={(e) => setNewSubtaskTitle(e.target.value)}
                    placeholder="새 부작업(Subtask) 제목..."
                    className="flex-1 text-xs border border-slate-200 rounded-lg px-3 py-1.5 outline-none focus:border-blue-500"
                  />
                  <button
                    type="submit"
                    className="px-3 py-1.5 rounded-lg bg-indigo-600 text-white text-xs flex items-center gap-1"
                  >
                    <Plus className="w-3.5 h-3.5" />
                    하위 생성
                  </button>
                </form>
              </div>

              <div className="space-y-2.5">
                <div className="flex items-center gap-2 text-sm font-semibold text-slate-800">
                  <ListChecks className="w-4 h-4 text-blue-600" />
                  체크리스트 ({taskPanel?.checklists.filter((c) => c.completed).length ?? 0}/
                  {taskPanel?.checklists.length ?? 0})
                </div>
                <div className="space-y-1.5">
                  {(taskPanel?.checklists ?? []).map((chk) => (
                    <div
                      key={chk.id}
                      className="flex items-center justify-between px-3 py-1.5 rounded-lg bg-slate-50 border border-slate-200 text-xs"
                    >
                      <label className="flex items-center gap-2 cursor-pointer flex-1">
                        <input
                          type="checkbox"
                          checked={chk.completed}
                          onChange={async () => {
                            await nexusApi.toggleChecklistItem(
                              workspaceId,
                              issue.projectId,
                              issue.id,
                              chk.id
                            );
                            onIssueUpdated();
                            await loadAll(issue.issueKey);
                          }}
                        />
                        <span className={chk.completed ? 'line-through text-slate-400' : 'text-slate-800'}>
                          {chk.title}
                        </span>
                      </label>
                      <button
                        type="button"
                        onClick={async () => {
                          await nexusApi.deleteChecklistItem(
                            workspaceId,
                            issue.projectId,
                            issue.id,
                            chk.id
                          );
                          onIssueUpdated();
                          await loadAll(issue.issueKey);
                        }}
                        className="text-slate-400 hover:text-red-600"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))}
                </div>
                <form
                  onSubmit={async (e) => {
                    e.preventDefault();
                    if (!newChecklistTitle.trim()) {
                      return;
                    }
                    await nexusApi.addChecklistItem(
                      workspaceId,
                      issue.projectId,
                      issue.id,
                      newChecklistTitle.trim()
                    );
                    setNewChecklistTitle('');
                    onIssueUpdated();
                    await loadAll(issue.issueKey);
                  }}
                  className="flex gap-2"
                >
                  <input
                    type="text"
                    value={newChecklistTitle}
                    onChange={(e) => setNewChecklistTitle(e.target.value)}
                    placeholder="체크리스트 항목 추가..."
                    className="flex-1 text-xs border border-slate-200 rounded-lg px-3 py-1.5 outline-none focus:border-blue-500"
                  />
                  <button type="submit" className="px-3 py-1.5 rounded-lg bg-slate-800 text-white text-xs">
                    추가
                  </button>
                </form>
              </div>

              <div className="space-y-2.5">
                <div className="flex items-center gap-2 text-sm font-semibold text-slate-800">
                  <ShieldAlert className="w-4 h-4 text-amber-600" />
                  이슈 연결 및 백링크 ({(taskPanel?.relations.length ?? 0) + backlinks.length})
                </div>
                {(taskPanel?.relations ?? []).map((rel) => (
                  <div
                    key={rel.id}
                    className="flex items-center justify-between px-3 py-2 rounded-lg bg-slate-50 border border-slate-200 text-xs"
                  >
                    <div className="flex items-center gap-2 min-w-0">
                      <span className="px-1.5 py-0.5 rounded bg-slate-200 text-slate-700 font-semibold text-[10px]">
                        {rel.relationType === 'BLOCKS'
                          ? rel.direction === 'OUTGOING'
                            ? '차단함 (BLOCKS)'
                            : '선행됨 (BLOCKED BY)'
                          : rel.relationType}
                      </span>
                      <button
                        type="button"
                        onClick={() => onOpenIssueKey(rel.relatedIssueKey)}
                        className="font-mono font-semibold text-blue-700 hover:underline"
                      >
                        {rel.relatedIssueKey}
                      </button>
                      <span className="truncate text-slate-700">{rel.relatedTitle}</span>
                    </div>
                    <div className="flex items-center gap-2 shrink-0">
                      <span
                        className="px-2 py-0.5 rounded-full text-white text-[10px]"
                        style={{ backgroundColor: rel.relatedStatusColor }}
                      >
                        {rel.relatedStatusName}
                      </span>
                      <button
                        type="button"
                        onClick={async () => {
                          await nexusApi.removeIssueRelation(workspaceId, rel.id);
                          onIssueUpdated();
                          await loadAll(issue.issueKey);
                        }}
                        className="text-slate-400 hover:text-red-600"
                      >
                        <X className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                ))}

                {backlinks.map((bl) => (
                  <button
                    key={`${bl.pageId}-${bl.linkType}`}
                    type="button"
                    onClick={() => {
                      onNavigateToPage(bl.spaceId, bl.pageId);
                      onClose();
                    }}
                    className="w-full flex items-center justify-between px-3 py-2 rounded-lg border border-slate-200 hover:bg-emerald-50/70 text-left transition text-xs"
                  >
                    <div className="flex items-center gap-2 min-w-0">
                      <FileText className="w-4 h-4 text-emerald-600 shrink-0" />
                      <span className="font-mono text-slate-500">{bl.spaceKey}</span>
                      <span className="font-medium text-slate-800 truncate">{bl.pageTitle}</span>
                    </div>
                    <span className="text-[10px] px-2 py-0.5 rounded bg-emerald-100 text-emerald-800 shrink-0">
                      mentioned In ({bl.linkType})
                    </span>
                  </button>
                ))}

                <form
                  onSubmit={async (e) => {
                    e.preventDefault();
                    if (!relationTargetId) {
                      return;
                    }
                    try {
                      setErrorMsg(null);
                      await nexusApi.addIssueRelation(
                        workspaceId,
                        issue.projectId,
                        issue.id,
                        Number(relationTargetId),
                        relationType
                      );
                      setRelationTargetId('');
                      onIssueUpdated();
                      await loadAll(issue.issueKey);
                    } catch (err) {
                      setErrorMsg(extractErrorMessage(err));
                    }
                  }}
                  className="flex flex-wrap gap-2 text-xs"
                >
                  <select
                    value={relationType}
                    onChange={(e) => setRelationType(e.target.value as IssueRelationType)}
                    className="border border-slate-200 rounded-lg px-2 py-1.5"
                  >
                    <option value="BLOCKS">BLOCKS (이 이슈가 대상을 막음)</option>
                    <option value="RELATES_TO">RELATES_TO</option>
                    <option value="DUPLICATES">DUPLICATES</option>
                  </select>
                  <select
                    value={relationTargetId}
                    onChange={(e) => setRelationTargetId(e.target.value)}
                    className="flex-1 min-w-[160px] border border-slate-200 rounded-lg px-2 py-1.5"
                  >
                    <option value="">대상 이슈 선택...</option>
                    {projectIssues
                      .filter((p) => p.id !== issue.id)
                      .map((p) => (
                        <option key={p.id} value={p.id}>
                          [{p.issueKey}] {p.title}
                        </option>
                      ))}
                  </select>
                  <button type="submit" className="px-3 py-1.5 rounded-lg bg-slate-800 text-white">
                    연결
                  </button>
                </form>
              </div>

              <div className="space-y-3 pt-2 border-t border-slate-200">
                <div className="flex items-center justify-between gap-2">
                  <span className="flex items-center gap-2 text-sm font-semibold text-slate-800">
                    <MessageSquare className="w-4 h-4 text-slate-500" />
                    댓글 및 1단계 대댓글 ({totalCommentCount})
                  </span>
                  <button
                    type="button"
                    onClick={() => setCommentOrder((prev) => (prev === 'ASC' ? 'DESC' : 'ASC'))}
                    className="inline-flex items-center gap-1 text-[11px] px-2 py-1 rounded border border-slate-200 bg-white hover:bg-slate-50 text-slate-600"
                  >
                    <ArrowUpDown className="w-3 h-3" />
                    {commentOrder === 'ASC' ? '오래된순' : '최신순'}
                  </button>
                </div>

                <form onSubmit={handleAddComment} className="space-y-2 relative">
                  <div className="flex gap-2">
                    <div className="relative flex-1">
                      <input
                        ref={commentInputRef}
                        type="text"
                        value={commentBody}
                        onChange={(e) => handleCommentInputChange(e.target.value, 'root')}
                        onKeyDown={(e) => handleMentionKeyDown(e, 'root')}
                        placeholder="댓글 추가... (@ 입력 시 멤버 멘션, 화살표/Enter 선택)"
                        className="w-full text-sm border border-slate-200 rounded-lg px-3 py-2 pr-8 outline-none focus:border-blue-500"
                      />
                      <button
                        type="button"
                        onClick={() => {
                          setMentionHighlightIdx(0);
                          setShowRootMentionMenu((prev) => !prev);
                        }}
                        className="absolute right-2 top-1/2 -translate-y-1/2 text-slate-400 hover:text-blue-600"
                        title="멤버 멘션 추가"
                      >
                        <AtSign className="w-4 h-4" />
                      </button>
                    </div>
                    <button
                      type="submit"
                      className="px-3.5 py-2 rounded-lg bg-gradient-to-r from-indigo-600 to-violet-600 text-white text-xs font-semibold hover:from-indigo-700 hover:to-violet-700 flex items-center gap-1 shrink-0"
                    >
                      <Send className="w-3.5 h-3.5" />
                      등록
                    </button>
                  </div>

                  {showRootMentionMenu && getMentionCandidates(commentBody).length > 0 && (
                    <div className="border border-slate-200 rounded-lg bg-white shadow-lg p-1.5 max-h-40 overflow-y-auto space-y-0.5 text-xs z-20">
                      {getMentionCandidates(commentBody).map((member, idx) => (
                        <button
                          key={member.userId}
                          type="button"
                          onClick={() => handleSelectMention(member, 'root')}
                          className={`w-full flex items-center justify-between px-2.5 py-1.5 rounded text-left ${
                            idx === mentionHighlightIdx % getMentionCandidates(commentBody).length
                              ? 'bg-blue-100 text-blue-900'
                              : 'hover:bg-blue-50'
                          }`}
                        >
                          <span className="font-medium flex items-center gap-2">
                            <span
                              className="w-2 h-2 rounded-full"
                              style={{ backgroundColor: member.avatarColor }}
                            />
                            @{member.displayName}
                          </span>
                          <span className="text-slate-400">{member.email}</span>
                        </button>
                      ))}
                    </div>
                  )}

                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                    <label
                      className={`flex items-center gap-2 ${
                        hasOpenPr ? 'text-slate-600 cursor-pointer' : 'text-slate-400 cursor-not-allowed'
                      }`}
                    >
                      <input
                        type="checkbox"
                        disabled={!hasOpenPr}
                        checked={hasOpenPr && shareToGithub}
                        onChange={(e) => setShareToGithub(e.target.checked)}
                      />
                      GitHub 연결 PR에도 함께 남기기
                      {!hasOpenPr && <span className="text-[11px]">(연결된 오픈 PR 없음)</span>}
                    </label>
                    <span className="text-[11px] text-slate-400">
                      프로 팁: 댓글을 추가하려면 <kbd className="px-1 py-0.5 border border-slate-300 rounded bg-slate-50 font-mono text-slate-600">m</kbd> 을 누르세요
                    </span>
                  </div>
                </form>

                <div className="space-y-3">
                  {displayedComments.map((cmt) => (
                    <div
                      key={cmt.id}
                      className="p-3 rounded-lg bg-slate-50 border border-slate-200 space-y-2"
                    >
                      <div className="flex items-center justify-between gap-2 text-xs">
                        <div className="flex items-center gap-2 min-w-0">
                          <span
                            className="w-2.5 h-2.5 rounded-full shrink-0"
                            style={{ backgroundColor: cmt.authorAvatarColor }}
                          />
                          <span className="font-semibold text-slate-800 truncate">
                            {cmt.externalAuthorName ?? cmt.authorName}
                          </span>
                          {cmt.externalSource === 'GITHUB' && (
                            <span className="px-1.5 py-0.5 rounded bg-slate-800 text-white text-[10px]">
                              GitHub PR
                            </span>
                          )}
                          {cmt.edited && !cmt.deleted && (
                            <span className="text-[11px] text-slate-400">(수정됨)</span>
                          )}
                          {(cmt.replies ?? []).length > 0 && (
                            <span className="px-1.5 py-0.5 rounded bg-blue-50 text-blue-700 text-[10px] font-medium">
                              답글 {cmt.replies.length}
                            </span>
                          )}
                        </div>
                        <span className="text-slate-400 shrink-0">
                          {new Date(cmt.createdAt).toLocaleString('ko-KR')}
                        </span>
                      </div>

                      {cmt.deleted ? (
                        <p className="text-sm italic text-slate-400">{cmt.body}</p>
                      ) : editingCommentId === cmt.id ? (
                        <div className="flex gap-2">
                          <input
                            type="text"
                            value={editingBody}
                            onChange={(e) => setEditingBody(e.target.value)}
                            className="flex-1 text-sm border border-blue-300 rounded-md px-2.5 py-1.5 bg-white outline-none"
                          />
                          <button
                            type="button"
                            onClick={() => void handleSaveEditedComment(cmt.id)}
                            className="px-2.5 py-1 rounded bg-blue-600 text-white text-xs font-medium hover:bg-blue-700"
                          >
                            저장
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setEditingCommentId(null);
                              setEditingBody('');
                            }}
                            className="px-2.5 py-1 rounded border border-slate-200 bg-white text-xs text-slate-600 hover:bg-slate-100"
                          >
                            취소
                          </button>
                        </div>
                      ) : (
                        <p className="text-sm text-slate-700 whitespace-pre-wrap leading-relaxed">
                          {renderCommentBodyWithMentions(cmt.body)}
                        </p>
                      )}

                      {!cmt.deleted && editingCommentId !== cmt.id && (
                        <div className="flex items-center gap-3 text-[11px] text-slate-500">
                          <button
                            type="button"
                            onClick={() => {
                              if (replyToCommentId === cmt.id) {
                                setReplyToCommentId(null);
                                setReplyBody('');
                                setReplyMentionedIds([]);
                                setReplyShareToGithub(false);
                                setShowReplyMentionMenu(false);
                              } else {
                                setReplyToCommentId(cmt.id);
                                setReplyBody('');
                                setReplyMentionedIds([]);
                                setReplyShareToGithub(false);
                                setShowReplyMentionMenu(false);
                              }
                            }}
                            className="flex items-center gap-1 hover:text-blue-600 font-medium"
                          >
                            <CornerDownRight className="w-3 h-3" />
                            답글
                          </button>
                          {canEditComment(cmt) && (
                            <button
                              type="button"
                              onClick={() => {
                                setEditingCommentId(cmt.id);
                                setEditingBody(cmt.body);
                              }}
                              className="flex items-center gap-1 hover:text-blue-600"
                            >
                              <Pencil className="w-3 h-3" />
                              수정
                            </button>
                          )}
                          {canManageCommentDelete(cmt) && (
                            <button
                              type="button"
                              onClick={() => void handleDeleteComment(cmt.id)}
                              className="flex items-center gap-1 hover:text-red-600"
                            >
                              <Trash2 className="w-3 h-3" />
                              삭제
                            </button>
                          )}
                        </div>
                      )}

                      {replyToCommentId === cmt.id && (
                        <form
                          onSubmit={(e) => void handleAddReply(e, cmt.id)}
                          className="ml-5 pl-3 border-l-2 border-blue-200 space-y-1.5 pt-1"
                        >
                          <div className="flex gap-2">
                            <div className="relative flex-1">
                              <input
                                ref={replyInputRef}
                                type="text"
                                value={replyBody}
                                onChange={(e) => handleCommentInputChange(e.target.value, 'reply')}
                                onKeyDown={(e) => handleMentionKeyDown(e, 'reply')}
                                placeholder="1단계 답글을 입력하세요... (@멘션 가능)"
                                className="w-full text-xs border border-slate-200 rounded-md px-2.5 py-1.5 pr-7 bg-white outline-none focus:border-blue-500"
                              />
                              <button
                                type="button"
                                onClick={() => {
                                  setMentionHighlightIdx(0);
                                  setShowReplyMentionMenu((prev) => !prev);
                                }}
                                className="absolute right-2 top-1/2 -translate-y-1/2 text-slate-400 hover:text-blue-600"
                                title="멤버 멘션 추가"
                              >
                                <AtSign className="w-3.5 h-3.5" />
                              </button>
                            </div>
                            <button
                              type="submit"
                              className="px-2.5 py-1.5 rounded-md bg-blue-600 text-white text-xs font-medium hover:bg-blue-700"
                            >
                              답글 등록
                            </button>
                            <button
                              type="button"
                              onClick={() => {
                                setReplyToCommentId(null);
                                setReplyBody('');
                                setReplyMentionedIds([]);
                                setShowReplyMentionMenu(false);
                              }}
                              className="px-2 py-1.5 rounded-md border border-slate-200 bg-white text-xs text-slate-600"
                            >
                              취소
                            </button>
                          </div>

                          {showReplyMentionMenu && getMentionCandidates(replyBody).length > 0 && (
                            <div className="border border-slate-200 rounded-lg bg-white shadow-md p-1.5 max-h-32 overflow-y-auto space-y-0.5 text-xs">
                              {getMentionCandidates(replyBody).map((member, idx) => (
                                <button
                                  key={member.userId}
                                  type="button"
                                  onClick={() => handleSelectMention(member, 'reply')}
                                  className={`w-full flex items-center justify-between px-2 py-1 rounded text-left ${
                                    idx === mentionHighlightIdx % getMentionCandidates(replyBody).length
                                      ? 'bg-blue-100 text-blue-900'
                                      : 'hover:bg-blue-50'
                                  }`}
                                >
                                  <span className="font-medium text-slate-800">@{member.displayName}</span>
                                  <span className="text-slate-400">{member.email}</span>
                                </button>
                              ))}
                            </div>
                          )}

                          {hasOpenPr && (
                            <label className="flex items-center gap-1.5 text-[11px] text-slate-600 cursor-pointer">
                              <input
                                type="checkbox"
                                checked={replyShareToGithub}
                                onChange={(e) => setReplyShareToGithub(e.target.checked)}
                              />
                              GitHub 연결 PR에도 함께 남기기
                            </label>
                          )}
                        </form>
                      )}

                      {(cmt.replies ?? []).length > 0 && (
                        <div className="ml-5 pl-3 border-l-2 border-slate-200 space-y-2 pt-1">
                          {cmt.replies.map((reply) => (
                            <div
                              key={reply.id}
                              className="p-2.5 rounded-lg bg-white border border-slate-200 space-y-1.5"
                            >
                              <div className="flex items-center justify-between gap-2 text-xs">
                                <div className="flex items-center gap-2 min-w-0">
                                  <span
                                    className="w-2 h-2 rounded-full shrink-0"
                                    style={{ backgroundColor: reply.authorAvatarColor }}
                                  />
                                  <span className="font-semibold text-slate-800 truncate">
                                    {reply.externalAuthorName ?? reply.authorName}
                                  </span>
                                  {reply.externalSource === 'GITHUB' && (
                                    <span className="px-1.5 py-0.5 rounded bg-slate-800 text-white text-[10px]">
                                      GitHub PR
                                    </span>
                                  )}
                                  {reply.edited && (
                                    <span className="text-[11px] text-slate-400">(수정됨)</span>
                                  )}
                                </div>
                                <span className="text-slate-400 shrink-0">
                                  {new Date(reply.createdAt).toLocaleString('ko-KR')}
                                </span>
                              </div>

                              {editingCommentId === reply.id ? (
                                <div className="flex gap-2">
                                  <input
                                    type="text"
                                    value={editingBody}
                                    onChange={(e) => setEditingBody(e.target.value)}
                                    className="flex-1 text-xs border border-blue-300 rounded-md px-2 py-1 bg-white outline-none"
                                  />
                                  <button
                                    type="button"
                                    onClick={() => void handleSaveEditedComment(reply.id)}
                                    className="px-2 py-1 rounded bg-blue-600 text-white text-xs font-medium hover:bg-blue-700"
                                  >
                                    저장
                                  </button>
                                  <button
                                    type="button"
                                    onClick={() => {
                                      setEditingCommentId(null);
                                      setEditingBody('');
                                    }}
                                    className="px-2 py-1 rounded border border-slate-200 bg-white text-xs text-slate-600"
                                  >
                                    취소
                                  </button>
                                </div>
                              ) : (
                                <p className="text-sm text-slate-700 whitespace-pre-wrap leading-relaxed">
                                  {renderCommentBodyWithMentions(reply.body)}
                                </p>
                              )}

                              {editingCommentId !== reply.id &&
                                (canEditComment(reply) || canManageCommentDelete(reply)) && (
                                  <div className="flex items-center gap-3 text-[11px] text-slate-500">
                                    {canEditComment(reply) && (
                                      <button
                                        type="button"
                                        onClick={() => {
                                          setEditingCommentId(reply.id);
                                          setEditingBody(reply.body);
                                        }}
                                        className="flex items-center gap-1 hover:text-blue-600"
                                      >
                                        <Pencil className="w-3 h-3" />
                                        수정
                                      </button>
                                    )}
                                    {canManageCommentDelete(reply) && (
                                      <button
                                        type="button"
                                        onClick={() => void handleDeleteComment(reply.id)}
                                        className="flex items-center gap-1 hover:text-red-600"
                                      >
                                        <Trash2 className="w-3 h-3" />
                                        삭제
                                      </button>
                                    )}
                                  </div>
                                )}
                            </div>
                          ))}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            </div>

            <aside className={wideMode ? 'lg:col-span-4 space-y-4' : 'space-y-4'}>
              <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-3 text-xs">
                <div className="font-bold text-slate-700">사람</div>
                <div>
                  <div className="flex items-center justify-between mb-1">
                    <label className="text-slate-500">담당자</label>
                    {currentUserId && issue.assigneeId !== currentUserId && (
                      <button
                        type="button"
                        onClick={() => void handleQuickFieldChange({ assigneeId: currentUserId })}
                        className="text-blue-600 hover:underline font-medium"
                      >
                        나에게 할당
                      </button>
                    )}
                  </div>
                  <select
                    value={issue.assigneeId ?? ''}
                    onChange={(e) =>
                      void handleQuickFieldChange({
                        assigneeId: e.target.value ? Number(e.target.value) : null,
                      })
                    }
                    className="w-full border border-slate-200 rounded-md px-2.5 py-1.5 bg-white"
                  >
                    <option value="">미배정</option>
                    {members.map((m) => (
                      <option key={m.userId} value={m.userId}>
                        {m.displayName}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-slate-500 mb-1">보고자 (Reporter)</label>
                  <select
                    value={issue.reporterId}
                    onChange={(e) => void handleReporterChange(Number(e.target.value))}
                    className="w-full border border-slate-200 rounded-md px-2.5 py-1.5 bg-white"
                  >
                    {members.map((m) => (
                      <option key={m.userId} value={m.userId}>
                        {m.displayName}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="space-y-2 pt-2 border-t border-slate-200">
                  <div className="flex items-center justify-between">
                    <span className="text-slate-500">지켜보는 사람 (Watchers)</span>
                    <span className="px-1.5 py-0.5 rounded bg-slate-200 text-slate-700 font-bold">
                      {watcherSummary?.watchers.length ?? 0}
                    </span>
                  </div>
                  <button
                    type="button"
                    onClick={() => void handleToggleWatch()}
                    className={`w-full flex items-center justify-center gap-1.5 border rounded-md px-2.5 py-1.5 transition ${
                      watcherSummary?.watching
                        ? 'bg-blue-50 border-blue-300 text-blue-700 font-semibold'
                        : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-100'
                    }`}
                  >
                    {watcherSummary?.watching ? (
                      <Eye className="w-3.5 h-3.5" />
                    ) : (
                      <EyeOff className="w-3.5 h-3.5 text-slate-400" />
                    )}
                    {watcherSummary?.watching ? '이 이슈 지켜보는 중' : '이 이슈 지켜보기 시작'}
                  </button>
                  <div className="flex flex-wrap gap-1.5">
                    {(watcherSummary?.watchers ?? []).map((watcher) => (
                      <span
                        key={watcher.userId}
                        className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-white border border-slate-200 text-[11px] text-slate-700"
                      >
                        <span
                          className="w-2 h-2 rounded-full shrink-0"
                          style={{ backgroundColor: watcher.avatarColor }}
                        />
                        {watcher.displayName}
                        <button
                          type="button"
                          onClick={() => void handleRemoveWatcher(watcher.userId)}
                          className="text-slate-400 hover:text-red-600"
                          title="워처 제거"
                        >
                          <X className="w-3 h-3" />
                        </button>
                      </span>
                    ))}
                  </div>
                  {availableWatchersToAdd.length > 0 && (
                    <select
                      value=""
                      onChange={(e) => {
                        const targetId = Number(e.target.value);
                        if (targetId) {
                          void handleAddWatcher(targetId);
                        }
                      }}
                      className="w-full border border-dashed border-slate-300 rounded-md px-2 py-1 bg-white text-[11px] text-slate-600"
                    >
                      <option value="">+ 지켜보는 사람 추가...</option>
                      {availableWatchersToAdd.map((m) => (
                        <option key={m.userId} value={m.userId}>
                          {m.displayName}
                        </option>
                      ))}
                    </select>
                  )}
                </div>
              </div>

              <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-2.5 text-xs">
                <div className="font-bold text-slate-700 flex items-center gap-1.5">
                  <Calendar className="w-3.5 h-3.5 text-slate-500" />
                  날짜 및 일정
                </div>
                {issueCreatedAt && (
                  <div className="flex justify-between text-slate-600">
                    <span>생성일</span>
                    <span className="font-medium text-slate-800">
                      {new Date(issueCreatedAt).toLocaleString('ko-KR')}
                    </span>
                  </div>
                )}
                <div className="flex justify-between text-slate-600">
                  <span>변경일</span>
                  <span className="font-medium text-slate-800">
                    {new Date(issue.updatedAt).toLocaleString('ko-KR')}
                  </span>
                </div>
                <div className="pt-1 space-y-2 border-t border-slate-200">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-slate-500">시작일</span>
                    <input
                      type="date"
                      value={startDate}
                      onChange={(e) => setStartDate(e.target.value)}
                      className="border border-slate-200 rounded px-2 py-1 bg-white"
                    />
                  </div>
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-slate-500">종료일</span>
                    <input
                      type="date"
                      value={dueDate}
                      onChange={(e) => setDueDate(e.target.value)}
                      className="border border-slate-200 rounded px-2 py-1 bg-white"
                    />
                  </div>
                </div>
              </div>

              <div className="space-y-3 p-4 rounded-xl bg-slate-900 text-slate-100">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2 text-xs font-bold">
                    <GitBranch className="w-4 h-4 text-emerald-400" />
                    Git Integration
                  </div>
                  {projectBindings.length > 0 && (
                    <button
                      type="button"
                      onClick={async () => {
                        try {
                          setErrorMsg(null);
                          await nexusApi.createIssueBranch(workspaceId, issue.id, {
                            repoBindingId: projectBindings[0].id,
                            createRemoteOnGithub: false,
                          });
                          await loadAll(issue.issueKey);
                        } catch (err) {
                          setErrorMsg(extractErrorMessage(err));
                        }
                      }}
                      className="px-2 py-1 rounded bg-emerald-600 hover:bg-emerald-500 text-white text-[11px] font-medium"
                    >
                      + Create branch
                    </button>
                  )}
                </div>

                {(devPanel?.branches ?? []).length > 0 && (
                  <div className="space-y-1.5 text-xs">
                    {devPanel?.branches.map((br) => (
                      <div
                        key={br.id}
                        className="flex items-center justify-between px-2.5 py-1.5 rounded bg-slate-800 border border-slate-700"
                      >
                        <span className="font-mono text-emerald-300 truncate">{br.branchName}</span>
                        <button
                          type="button"
                          onClick={() => {
                            void navigator.clipboard.writeText(`git checkout -b ${br.branchName}`);
                            setCopiedBranch(br.branchName);
                            window.setTimeout(() => setCopiedBranch(null), 1500);
                          }}
                          className="flex items-center gap-1 text-slate-300 hover:text-white shrink-0 ml-2"
                        >
                          {copiedBranch === br.branchName ? (
                            <Check className="w-3.5 h-3.5 text-emerald-400" />
                          ) : (
                            <Copy className="w-3.5 h-3.5" />
                          )}
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                {(devPanel?.pullRequests ?? []).length > 0 && (
                  <div className="space-y-1.5 text-xs">
                    {devPanel?.pullRequests.map((pr) => (
                      <div
                        key={pr.id}
                        className="flex items-center justify-between px-2.5 py-2 rounded bg-slate-800 border border-slate-700"
                      >
                        <div className="flex items-center gap-2 min-w-0">
                          <GitPullRequest
                            className={`w-3.5 h-3.5 shrink-0 ${
                              pr.merged ? 'text-purple-400' : 'text-emerald-400'
                            }`}
                          />
                          <span className="font-mono text-slate-400">#{pr.prNumber}</span>
                          <span className="truncate">{pr.title}</span>
                        </div>
                        <div className="flex items-center gap-2 shrink-0 ml-2">
                          <span
                            className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                              pr.merged
                                ? 'bg-purple-600 text-white'
                                : pr.state === 'OPEN'
                                  ? 'bg-emerald-600 text-white'
                                  : 'bg-slate-600 text-slate-200'
                            }`}
                          >
                            {pr.merged ? 'MERGED' : pr.state}
                          </span>
                          <a
                            href={pr.htmlUrl}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="text-slate-400 hover:text-white"
                          >
                            <ExternalLink className="w-3.5 h-3.5" />
                          </a>
                        </div>
                      </div>
                    ))}
                  </div>
                )}

                {(devPanel?.commits ?? []).length > 0 && (
                  <div className="space-y-1 text-xs">
                    {devPanel?.commits.slice(0, 5).map((cm) => (
                      <div key={cm.id} className="flex items-center gap-2 text-slate-300">
                        <GitCommit className="w-3.5 h-3.5 text-slate-500 shrink-0" />
                        <span className="font-mono text-sky-400 shrink-0">
                          {cm.commitSha.slice(0, 7)}
                        </span>
                        <span className="truncate">{cm.message}</span>
                      </div>
                    ))}
                  </div>
                )}

                {devPanel &&
                  devPanel.branches.length === 0 &&
                  devPanel.pullRequests.length === 0 &&
                  devPanel.commits.length === 0 && (
                    <p className="text-xs text-slate-400">연결된 브랜치나 PR이 없습니다.</p>
                  )}
              </div>
            </aside>
          </div>
        </div>
      </div>
    </div>
  );
};
