import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  ChevronRight,
  Download,
  Edit3,
  Eye,
  FileText,
  FolderInput,
  History,
  Lock,
  Paperclip,
  Plus,
  RotateCcw,
  Save,
  Trash2,
  Users,
  X,
} from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import { extractErrorMessage } from '../api/client';
import type {
  AttachmentItem,
  EditorPresence,
  IssuePriority,
  IssueSummary,
  IssueType,
  PageBreadcrumb,
  PageDetail,
  PageDraft,
  PagePermission,
  PagePermissionType,
  PageTreeItem,
  PageVersion,
  Project,
  Space,
  WorkspaceMember,
} from '../types/nexus';
import { TipTapWikiEditor, extractEmbeddedIssueKeys } from './TipTapWikiEditor';

interface TreeNode extends PageTreeItem {
  children: TreeNode[];
}

const buildTree = (items: PageTreeItem[]): TreeNode[] => {
  const map = new Map<number, TreeNode>();
  items.forEach((item) => map.set(item.id, { ...item, children: [] }));
  const roots: TreeNode[] = [];
  items.forEach((item) => {
    const node = map.get(item.id);
    if (!node) {
      return;
    }
    if (item.parentId && map.has(item.parentId)) {
      map.get(item.parentId)?.children.push(node);
    } else {
      roots.push(node);
    }
  });
  return roots;
};

interface KnowledgeWikiViewProps {
  workspaceId: number;
  currentUserId: number;
  spaces: Space[];
  selectedSpaceId: number | null;
  selectedPageId: number | null;
  projects: Project[];
  allIssues: IssueSummary[];
  members: WorkspaceMember[];
  onSelectSpace: (spaceId: number) => void;
  onSelectPage: (pageId: number | null) => void;
  onOpenIssue: (issueKey: string) => void;
  onRefreshGlobal: () => void;
}

export const KnowledgeWikiView: React.FC<KnowledgeWikiViewProps> = ({
  workspaceId,
  currentUserId,
  spaces,
  selectedSpaceId,
  selectedPageId,
  projects,
  allIssues,
  members,
  onSelectSpace,
  onSelectPage,
  onOpenIssue,
  onRefreshGlobal,
}) => {
  const [treeItems, setTreeItems] = useState<PageTreeItem[]>([]);
  const [pageDetail, setPageDetail] = useState<PageDetail | null>(null);
  const [breadcrumbs, setBreadcrumbs] = useState<PageBreadcrumb[]>([]);
  const [liveIssues, setLiveIssues] = useState<IssueSummary[]>([]);
  const [attachments, setAttachments] = useState<AttachmentItem[]>([]);
  const [editors, setEditors] = useState<EditorPresence[]>([]);

  const [isEditing, setIsEditing] = useState(false);
  const [draftTitle, setDraftTitle] = useState('');
  const [draftJson, setDraftJson] = useState('');
  const [serverDraft, setServerDraft] = useState<PageDraft | null>(null);
  const [conflictData, setConflictData] = useState<{
    latestVersion: number;
    latestTitle: string;
    latestContentJson: string;
  } | null>(null);

  const [showVersions, setShowVersions] = useState(false);
  const [versions, setVersions] = useState<PageVersion[]>([]);

  const [showPermissions, setShowPermissions] = useState(false);
  const [permType, setPermType] = useState<PagePermissionType>('VIEW');
  const [selectedPermUserIds, setSelectedPermUserIds] = useState<number[]>([]);

  const [showMoveModal, setShowMoveModal] = useState(false);
  const [moveTargetParentId, setMoveTargetParentId] = useState<string>('');

  const [deriveSeedText, setDeriveSeedText] = useState<string | null>(null);
  const [deriveTitle, setDeriveTitle] = useState('');
  const [deriveProjectId, setDeriveProjectId] = useState<number>(projects[0]?.id ?? 0);
  const [deriveType, setDeriveType] = useState<IssueType>('STORY');
  const [derivePriority, setDerivePriority] = useState<IssuePriority>('HIGH');

  const [newSpaceName, setNewSpaceName] = useState('');
  const [newSpaceKey, setNewSpaceKey] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const loadTree = async (spaceId: number) => {
    try {
      const items = await nexusApi.getPageTree(workspaceId, spaceId);
      setTreeItems(items);
      if (items.length > 0 && !selectedPageId) {
        onSelectPage(items[0].id);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  useEffect(() => {
    if (selectedSpaceId) {
      void loadTree(selectedSpaceId);
    }
  }, [selectedSpaceId, workspaceId]);

  const loadPage = async (pageId: number) => {
    try {
      setErrorMsg(null);
      setConflictData(null);
      const [detail, crumbs, files, myDraft] = await Promise.all([
        nexusApi.getPage(workspaceId, pageId),
        nexusApi.getBreadcrumbs(workspaceId, pageId),
        nexusApi.listAttachments(workspaceId, 'PAGE', pageId),
        nexusApi.getMyDraft(workspaceId, pageId),
      ]);
      setPageDetail(detail);
      if (detail.spaceId !== selectedSpaceId) {
        onSelectSpace(detail.spaceId);
      }
      setBreadcrumbs(crumbs);
      setAttachments(files);
      setDraftTitle(detail.title);
      setDraftJson(detail.contentJson);
      setServerDraft(myDraft);

      const embeddedKeys = extractEmbeddedIssueKeys(detail.contentJson);
      if (embeddedKeys.length > 0) {
        const cards = await nexusApi.resolveIssueCards(workspaceId, embeddedKeys);
        setLiveIssues(cards);
      } else {
        setLiveIssues([]);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
      setPageDetail(null);
    }
  };

  useEffect(() => {
    setIsEditing(false);
    if (selectedPageId) {
      void loadPage(selectedPageId);
    } else {
      setPageDetail(null);
      setBreadcrumbs([]);
    }
  }, [selectedPageId, workspaceId]);

  useEffect(() => {
    if (!isEditing || !selectedPageId) {
      return;
    }
    const sendBeat = async () => {
      try {
        const list = await nexusApi.sendPresenceHeartbeat(workspaceId, selectedPageId);
        setEditors(list.filter((e) => e.userId !== currentUserId));
      } catch {
        // Ignore transient presence errors
      }
    };
    void sendBeat();
    const interval = window.setInterval(() => {
      void sendBeat();
    }, 15000);

    return () => {
      window.clearInterval(interval);
      void nexusApi.leavePresence(workspaceId, selectedPageId).catch(() => {});
      setEditors([]);
    };
  }, [isEditing, selectedPageId, workspaceId, currentUserId]);

  useEffect(() => {
    if (!isEditing || !selectedPageId || !draftTitle.trim() || !draftJson) {
      return;
    }
    const timer = window.setTimeout(() => {
      void nexusApi
        .saveDraft(workspaceId, selectedPageId, { title: draftTitle, contentJson: draftJson })
        .catch(() => {});
    }, 2500);
    return () => window.clearTimeout(timer);
  }, [isEditing, selectedPageId, draftTitle, draftJson, workspaceId]);

  const treeNodes = useMemo(() => buildTree(treeItems), [treeItems]);

  const handleCreatePage = async (parentId: number | null) => {
    if (!selectedSpaceId) {
      return;
    }
    const title = window.prompt('새 페이지 제목을 입력하세요:', '새 기술 문서');
    if (!title || !title.trim()) {
      return;
    }
    try {
      setErrorMsg(null);
      const created = await nexusApi.createPage(workspaceId, selectedSpaceId, {
        parentId,
        title: title.trim(),
      });
      await loadTree(selectedSpaceId);
      onSelectPage(created.id);
      setIsEditing(true);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handlePublishSave = async (overrideVersion?: number) => {
    if (!pageDetail) {
      return;
    }
    try {
      setErrorMsg(null);
      const updated = await nexusApi.updatePage(workspaceId, pageDetail.id, {
        title: draftTitle,
        contentJson: draftJson,
        expectedVersion: overrideVersion ?? pageDetail.versionNo,
        changeSummary: '에디터 저장',
      });
      setPageDetail(updated);
      setConflictData(null);
      setServerDraft(null);
      setIsEditing(false);
      if (selectedSpaceId) {
        await loadTree(selectedSpaceId);
      }
      await loadPage(updated.id);
    } catch (err: unknown) {
      const msg = extractErrorMessage(err);
      const axiosErr = err as { response?: { status?: number; data?: { error?: { details?: Record<string, unknown> } } } };
      if (axiosErr?.response?.status === 409 && axiosErr.response.data?.error?.details) {
        const d = axiosErr.response.data.error.details;
        setConflictData({
          latestVersion: Number(d.latestVersion),
          latestTitle: String(d.latestTitle ?? ''),
          latestContentJson: String(d.latestContentJson ?? ''),
        });
      }
      setErrorMsg(msg);
    }
  };

  const handleOpenPermissions = async (type: PagePermissionType) => {
    if (!pageDetail) {
      return;
    }
    setPermType(type);
    setShowPermissions(true);
    try {
      const perms: PagePermission[] = await nexusApi.listPagePermissions(workspaceId, pageDetail.id);
      setSelectedPermUserIds(perms.filter((p) => p.permissionType === type).map((p) => p.userId));
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleSavePermissions = async () => {
    if (!pageDetail) {
      return;
    }
    try {
      await nexusApi.updatePagePermissions(workspaceId, pageDetail.id, permType, selectedPermUserIds);
      setShowPermissions(false);
      if (selectedSpaceId) {
        await loadTree(selectedSpaceId);
      }
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleDeriveIssueSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!pageDetail || !deriveProjectId || !deriveTitle.trim()) {
      return;
    }
    try {
      const res = await nexusApi.deriveIssueFromPage(workspaceId, pageDetail.id, {
        projectId: deriveProjectId,
        title: deriveTitle.trim(),
        descriptionText: deriveSeedText ?? undefined,
        issueType: deriveType,
        priority: derivePriority,
        appendEmbedToPage: true,
      });
      setDeriveSeedText(null);
      setDeriveTitle('');
      setPageDetail(res.page);
      setDraftTitle(res.page.title);
      setDraftJson(res.page.contentJson);
      await loadPage(res.page.id);
      onRefreshGlobal();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const renderTreeNodes = (nodes: TreeNode[], depth = 0): React.ReactNode =>
    nodes.map((node) => (
      <div key={node.id}>
        <div
          className={`group flex items-center justify-between pr-2 py-1.5 rounded-lg cursor-pointer text-xs transition ${
            selectedPageId === node.id
              ? 'bg-emerald-50 text-emerald-800 font-semibold'
              : 'text-slate-700 hover:bg-slate-100'
          }`}
          style={{ paddingLeft: `${8 + depth * 14}px` }}
          onClick={() => onSelectPage(node.id)}
        >
          <div className="flex items-center gap-1.5 min-w-0">
            <FileText className="w-3.5 h-3.5 shrink-0 text-emerald-600" />
            <span className="truncate">{node.title}</span>
            {node.restricted && <Lock className="w-3 h-3 text-amber-600 shrink-0" />}
          </div>
          <button
            type="button"
            onClick={(e) => {
              e.stopPropagation();
              void handleCreatePage(node.id);
            }}
            className="opacity-0 group-hover:opacity-100 p-0.5 rounded hover:bg-slate-200 text-slate-500"
            title="하위 페이지 추가"
          >
            <Plus className="w-3 h-3" />
          </button>
        </div>
        {node.children.length > 0 && renderTreeNodes(node.children, depth + 1)}
      </div>
    ));

  return (
    <div className="flex gap-5 min-h-[calc(100vh-140px)]">
      <aside className="w-72 shrink-0 bg-white rounded-xl border border-slate-200 p-3 flex flex-col gap-3">
        <div className="space-y-2">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-500 uppercase">지식 스페이스</span>
          </div>
          <select
            value={selectedSpaceId ?? ''}
            onChange={(e) => onSelectSpace(Number(e.target.value))}
            className="w-full text-xs border border-slate-200 rounded-lg px-2.5 py-2 bg-slate-50 font-medium"
          >
            {spaces.map((sp) => (
              <option key={sp.id} value={sp.id}>
                [{sp.spaceKey}] {sp.name}
              </option>
            ))}
          </select>
        </div>

        <div className="flex items-center justify-between pt-2 border-t border-slate-100">
          <span className="text-xs font-semibold text-slate-600">문서 트리</span>
          <button
            type="button"
            onClick={() => void handleCreatePage(null)}
            className="text-xs text-emerald-700 hover:underline flex items-center gap-1 font-medium"
          >
            <Plus className="w-3.5 h-3.5" />새 페이지
          </button>
        </div>

        <div className="flex-1 overflow-y-auto space-y-0.5">
          {treeNodes.length === 0 ? (
            <p className="text-xs text-slate-400 px-2 py-4">표시할 문서가 없습니다.</p>
          ) : (
            renderTreeNodes(treeNodes)
          )}
        </div>

        <form
          onSubmit={async (e) => {
            e.preventDefault();
            if (!newSpaceKey.trim() || !newSpaceName.trim()) {
              return;
            }
            try {
              const created = await nexusApi.createSpace(workspaceId, {
                spaceKey: newSpaceKey.trim().toUpperCase(),
                name: newSpaceName.trim(),
              });
              setNewSpaceKey('');
              setNewSpaceName('');
              onRefreshGlobal();
              onSelectSpace(created.id);
            } catch (err) {
              setErrorMsg(extractErrorMessage(err));
            }
          }}
          className="pt-3 border-t border-slate-100 space-y-1.5"
        >
          <span className="text-[11px] font-medium text-slate-500">새 스페이스 추가</span>
          <div className="flex gap-1">
            <input
              type="text"
              value={newSpaceKey}
              onChange={(e) => setNewSpaceKey(e.target.value)}
              placeholder="키(DOC)"
              className="w-16 text-xs border border-slate-200 rounded px-2 py-1 uppercase"
            />
            <input
              type="text"
              value={newSpaceName}
              onChange={(e) => setNewSpaceName(e.target.value)}
              placeholder="스페이스 이름"
              className="flex-1 min-w-0 text-xs border border-slate-200 rounded px-2 py-1"
            />
            <button type="submit" className="px-2 py-1 rounded bg-slate-800 text-white text-xs">
              +
            </button>
          </div>
        </form>
      </aside>

      <section className="flex-1 min-w-0 space-y-4">
        {errorMsg && (
          <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">{errorMsg}</div>
        )}

        {!pageDetail ? (
          <div className="bg-white rounded-xl border border-slate-200 p-12 text-center text-sm text-slate-500">
            왼쪽 트리에서 문서를 선택하거나 새 페이지를 생성하세요.
          </div>
        ) : (
          <>
            <div className="bg-white rounded-xl border border-slate-200 p-4 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <nav className="flex items-center gap-1 text-xs text-slate-500 flex-wrap">
                  {breadcrumbs.map((crumb, idx) => (
                    <React.Fragment key={crumb.id}>
                      {idx > 0 && <ChevronRight className="w-3.5 h-3.5 text-slate-300" />}
                      <button
                        type="button"
                        onClick={() => onSelectPage(crumb.id)}
                        className="hover:text-emerald-700 hover:underline"
                      >
                        {crumb.title}
                      </button>
                    </React.Fragment>
                  ))}
                </nav>

                <div className="flex flex-wrap items-center gap-2">
                  {editors.length > 0 && (
                    <span className="flex items-center gap-1 text-xs px-2.5 py-1 rounded-full bg-amber-100 text-amber-800">
                      <Users className="w-3.5 h-3.5" />
                      {editors.map((e) => e.displayName).join(', ')} 편집 중
                    </span>
                  )}
                  <span className="text-xs px-2 py-1 rounded bg-slate-100 text-slate-600">
                    v{pageDetail.versionNo}
                  </span>

                  <button
                    type="button"
                    onClick={() => void handleOpenPermissions('VIEW')}
                    className="px-2.5 py-1 rounded-lg border border-slate-200 text-xs text-slate-600 hover:bg-slate-50 flex items-center gap-1"
                  >
                    <Lock className="w-3.5 h-3.5" />
                    권한
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      setShowVersions(true);
                      const list = await nexusApi.listVersions(workspaceId, pageDetail.id);
                      setVersions(list);
                    }}
                    className="px-2.5 py-1 rounded-lg border border-slate-200 text-xs text-slate-600 hover:bg-slate-50 flex items-center gap-1"
                  >
                    <History className="w-3.5 h-3.5" />
                    이력
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setMoveTargetParentId(pageDetail.parentId ? String(pageDetail.parentId) : '');
                      setShowMoveModal(true);
                    }}
                    className="px-2.5 py-1 rounded-lg border border-slate-200 text-xs text-slate-600 hover:bg-slate-50 flex items-center gap-1"
                  >
                    <FolderInput className="w-3.5 h-3.5" />
                    이동
                  </button>

                  {!isEditing ? (
                    <button
                      type="button"
                      onClick={() => setIsEditing(true)}
                      className="px-3 py-1.5 rounded-lg bg-emerald-600 text-white text-xs font-medium hover:bg-emerald-700 flex items-center gap-1"
                    >
                      <Edit3 className="w-3.5 h-3.5" />
                      편집
                    </button>
                  ) : (
                    <>
                      <button
                        type="button"
                        onClick={() => void handlePublishSave()}
                        className="px-3 py-1.5 rounded-lg bg-blue-600 text-white text-xs font-medium hover:bg-blue-700 flex items-center gap-1"
                      >
                        <Save className="w-3.5 h-3.5" />
                        게시 저장
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setDraftTitle(pageDetail.title);
                          setDraftJson(pageDetail.contentJson);
                          setIsEditing(false);
                        }}
                        className="px-2.5 py-1.5 rounded-lg border border-slate-200 text-xs text-slate-600 hover:bg-slate-50 flex items-center gap-1"
                      >
                        <Eye className="w-3.5 h-3.5" />
                        취소
                      </button>
                    </>
                  )}
                  <button
                    type="button"
                    onClick={async () => {
                      if (!window.confirm('이 문서와 하위 문서를 모두 보관하시겠습니까?')) {
                        return;
                      }
                      await nexusApi.archivePage(workspaceId, pageDetail.id);
                      if (selectedSpaceId) {
                        await loadTree(selectedSpaceId);
                      }
                    }}
                    className="p-1.5 rounded-lg border border-slate-200 text-slate-400 hover:text-red-600 hover:border-red-200"
                    title="페이지 보관"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>

              {serverDraft && isEditing && (
                <div className="p-3 rounded-lg bg-blue-50 border border-blue-200 flex items-center justify-between text-xs text-blue-800">
                  <span>이전에 자동 임시저장된 초안이 있습니다 ({new Date(serverDraft.updatedAt).toLocaleTimeString('ko-KR')}).</span>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setDraftTitle(serverDraft.title);
                        setDraftJson(serverDraft.contentJson);
                        setServerDraft(null);
                      }}
                      className="px-2.5 py-1 rounded bg-blue-600 text-white font-medium"
                    >
                      초안 복구
                    </button>
                    <button type="button" onClick={() => setServerDraft(null)} className="text-blue-600 underline">
                      무시
                    </button>
                  </div>
                </div>
              )}

              {conflictData && (
                <div className="p-4 rounded-lg bg-amber-50 border border-amber-300 space-y-2 text-xs text-amber-900">
                  <div className="flex items-center gap-2 font-semibold">
                    <AlertTriangle className="w-4 h-4 text-amber-600" />
                    버전 충돌 감지 (내 기준 v{pageDetail.versionNo} vs 서버 최신 v{conflictData.latestVersion})
                  </div>
                  <p>다른 사용자가 먼저 저장했습니다. 서버 최신본으로 덮어쓰거나 내 수정사항을 최신 버전으로 강제 반영하세요.</p>
                  <div className="flex gap-2">
                    <button
                      type="button"
                      onClick={() => void handlePublishSave(conflictData.latestVersion)}
                      className="px-3 py-1 rounded bg-amber-600 text-white font-medium"
                    >
                      내 편집본으로 v{conflictData.latestVersion + 1} 저장
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setConflictData(null);
                        void loadPage(pageDetail.id);
                      }}
                      className="px-3 py-1 rounded bg-white border border-amber-300"
                    >
                      서버 최신본 불러오기
                    </button>
                  </div>
                </div>
              )}

              {isEditing ? (
                <input
                  type="text"
                  value={draftTitle}
                  onChange={(e) => setDraftTitle(e.target.value)}
                  className="w-full text-2xl font-bold text-slate-900 border-b border-slate-200 pb-2 outline-none focus:border-emerald-500"
                />
              ) : (
                <h1 className="text-2xl font-bold text-slate-900">{pageDetail.title}</h1>
              )}
              <div className="text-xs text-slate-400">
                작성: {pageDetail.createdByName} · 최종 수정: {pageDetail.updatedByName} (
                {new Date(pageDetail.updatedAt).toLocaleString('ko-KR')})
              </div>
            </div>

            <TipTapWikiEditor
              pageId={pageDetail.id}
              contentJson={draftJson}
              editable={isEditing}
              liveIssues={liveIssues}
              availableIssues={allIssues}
              onChangeJson={setDraftJson}
              onOpenIssue={onOpenIssue}
              onRequestDeriveIssue={(sel) => {
                setDeriveSeedText(sel);
                setDeriveTitle(sel.slice(0, 80));
                if (projects.length > 0 && !deriveProjectId) {
                  setDeriveProjectId(projects[0].id);
                }
              }}
            />

            <div className="bg-white rounded-xl border border-slate-200 p-4 space-y-2">
              <div className="flex items-center justify-between">
                <span className="flex items-center gap-2 text-xs font-semibold text-slate-700">
                  <Paperclip className="w-3.5 h-3.5" />
                  문서 첨부파일 ({attachments.length})
                </span>
                <label className="text-xs text-blue-600 hover:underline cursor-pointer">
                  + 파일 첨부
                  <input
                    type="file"
                    className="hidden"
                    onChange={async (e) => {
                      const file = e.target.files?.[0];
                      if (!file) {
                        return;
                      }
                      try {
                        const added = await nexusApi.uploadAttachment(workspaceId, 'PAGE', pageDetail.id, file);
                        setAttachments((prev) => [added, ...prev]);
                      } catch (err) {
                        setErrorMsg(extractErrorMessage(err));
                      } finally {
                        e.target.value = '';
                      }
                    }}
                  />
                </label>
              </div>
              {attachments.length > 0 && (
                <div className="flex flex-wrap gap-2">
                  {attachments.map((att) => (
                    <button
                      key={att.id}
                      type="button"
                      onClick={() => void nexusApi.downloadAttachment(workspaceId, att)}
                      className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-slate-50 border border-slate-200 text-xs hover:bg-slate-100"
                    >
                      <Download className="w-3 h-3 text-blue-600" />
                      {att.originalFilename}
                    </button>
                  ))}
                </div>
              )}
            </div>
          </>
        )}
      </section>

      {showVersions && pageDetail && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
          <div className="w-full max-w-lg rounded-xl bg-white shadow-xl border border-slate-200 overflow-hidden">
            <div className="flex items-center justify-between px-4 py-3 border-b border-slate-200">
              <h3 className="text-sm font-bold text-slate-900">문서 버전 이력</h3>
              <button type="button" onClick={() => setShowVersions(false)}>
                <X className="w-4 h-4 text-slate-400" />
              </button>
            </div>
            <div className="max-h-80 overflow-y-auto divide-y divide-slate-100">
              {versions.map((ver) => (
                <div key={ver.id} className="px-4 py-3 flex items-center justify-between text-xs">
                  <div>
                    <div className="font-semibold text-slate-800">
                      v{ver.versionNo} - {ver.title}
                    </div>
                    <div className="text-slate-500 mt-0.5">
                      {ver.createdByName} · {ver.changeSummary || '저장'} ·{' '}
                      {new Date(ver.createdAt).toLocaleString('ko-KR')}
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={async () => {
                      const restored = await nexusApi.restoreVersion(workspaceId, pageDetail.id, ver.versionNo);
                      setPageDetail(restored);
                      setDraftTitle(restored.title);
                      setDraftJson(restored.contentJson);
                      setShowVersions(false);
                    }}
                    className="px-2.5 py-1 rounded bg-slate-100 hover:bg-emerald-100 text-slate-700 hover:text-emerald-800 flex items-center gap-1"
                  >
                    <RotateCcw className="w-3 h-3" />
                    복원
                  </button>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {showPermissions && pageDetail && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
          <div className="w-full max-w-md rounded-xl bg-white shadow-xl border border-slate-200 p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-bold text-slate-900">페이지 접근 제한 (하위 문서 상속)</h3>
              <button type="button" onClick={() => setShowPermissions(false)}>
                <X className="w-4 h-4 text-slate-400" />
              </button>
            </div>
            <div className="flex gap-2 text-xs">
              {(['VIEW', 'EDIT'] as PagePermissionType[]).map((t) => (
                <button
                  key={t}
                  type="button"
                  onClick={() => void handleOpenPermissions(t)}
                  className={`px-3 py-1.5 rounded-lg font-medium ${
                    permType === t ? 'bg-slate-900 text-white' : 'bg-slate-100 text-slate-600'
                  }`}
                >
                  {t} 제한
                </button>
              ))}
            </div>
            <p className="text-xs text-slate-500">
              아무도 선택하지 않으면 워크스페이스 전체 멤버에게 열립니다. 사용자를 지정하면 선택된 멤버와 본인만 접근 가능하며 모든 하위 문서에 자동 상속됩니다.
            </p>
            <div className="max-h-48 overflow-y-auto space-y-2 border border-slate-200 rounded-lg p-3">
              {members.map((m) => {
                const checked = selectedPermUserIds.includes(m.userId);
                return (
                  <label key={m.userId} className="flex items-center gap-2 text-xs cursor-pointer">
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() =>
                        setSelectedPermUserIds((prev) =>
                          checked ? prev.filter((id) => id !== m.userId) : [...prev, m.userId]
                        )
                      }
                    />
                    <span className="font-medium text-slate-800">{m.displayName}</span>
                    <span className="text-slate-400">({m.email})</span>
                  </label>
                );
              })}
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setSelectedPermUserIds([])}
                className="px-3 py-1.5 rounded-lg border border-slate-200 text-xs"
              >
                제한 해제
              </button>
              <button
                type="button"
                onClick={() => void handleSavePermissions()}
                className="px-3 py-1.5 rounded-lg bg-blue-600 text-white text-xs font-medium"
              >
                권한 저장
              </button>
            </div>
          </div>
        </div>
      )}

      {showMoveModal && pageDetail && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
          <div className="w-full max-w-md rounded-xl bg-white shadow-xl border border-slate-200 p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-bold text-slate-900">문서 계층 이동 (Closure Table)</h3>
              <button type="button" onClick={() => setShowMoveModal(false)}>
                <X className="w-4 h-4 text-slate-400" />
              </button>
            </div>
            <select
              value={moveTargetParentId}
              onChange={(e) => setMoveTargetParentId(e.target.value)}
              className="w-full text-xs border border-slate-200 rounded-lg px-3 py-2"
            >
              <option value="">스페이스 최상위(루트)</option>
              {treeItems
                .filter((t) => t.id !== pageDetail.id)
                .map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.title}
                  </option>
                ))}
            </select>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowMoveModal(false)}
                className="px-3 py-1.5 rounded-lg border border-slate-200 text-xs"
              >
                취소
              </button>
              <button
                type="button"
                onClick={async () => {
                  try {
                    await nexusApi.movePage(workspaceId, pageDetail.id, {
                      targetParentId: moveTargetParentId ? Number(moveTargetParentId) : null,
                    });
                    setShowMoveModal(false);
                    if (selectedSpaceId) {
                      await loadTree(selectedSpaceId);
                    }
                    await loadPage(pageDetail.id);
                  } catch (err) {
                    setErrorMsg(extractErrorMessage(err));
                    setShowMoveModal(false);
                  }
                }}
                className="px-3 py-1.5 rounded-lg bg-blue-600 text-white text-xs font-medium"
              >
                이동 실행
              </button>
            </div>
          </div>
        </div>
      )}

      {deriveSeedText !== null && pageDetail && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4">
          <form
            onSubmit={handleDeriveIssueSubmit}
            className="w-full max-w-md rounded-xl bg-white shadow-xl border border-slate-200 p-5 space-y-4"
          >
            <div className="flex items-center justify-between">
              <h3 className="text-sm font-bold text-slate-900">문서에서 작업 이슈 생성 및 연결</h3>
              <button type="button" onClick={() => setDeriveSeedText(null)}>
                <X className="w-4 h-4 text-slate-400" />
              </button>
            </div>
            <div className="space-y-2 text-xs">
              <label className="block text-slate-500">대상 프로젝트</label>
              <select
                value={deriveProjectId}
                onChange={(e) => setDeriveProjectId(Number(e.target.value))}
                className="w-full border border-slate-200 rounded-lg px-3 py-2"
              >
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    [{p.projectKey}] {p.name}
                  </option>
                ))}
              </select>
              <label className="block text-slate-500">이슈 제목</label>
              <input
                type="text"
                value={deriveTitle}
                onChange={(e) => setDeriveTitle(e.target.value)}
                required
                className="w-full border border-slate-200 rounded-lg px-3 py-2"
              />
              <div className="grid grid-cols-2 gap-2">
                <select
                  value={deriveType}
                  onChange={(e) => setDeriveType(e.target.value as IssueType)}
                  className="border border-slate-200 rounded-lg px-2 py-2"
                >
                  {(['STORY', 'TASK', 'BUG'] as IssueType[]).map((t) => (
                    <option key={t} value={t}>
                      {t}
                    </option>
                  ))}
                </select>
                <select
                  value={derivePriority}
                  onChange={(e) => setDerivePriority(e.target.value as IssuePriority)}
                  className="border border-slate-200 rounded-lg px-2 py-2"
                >
                  {(['HIGHEST', 'HIGH', 'MEDIUM', 'LOW'] as IssuePriority[]).map((p) => (
                    <option key={p} value={p}>
                      {p}
                    </option>
                  ))}
                </select>
              </div>
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setDeriveSeedText(null)}
                className="px-3 py-1.5 rounded-lg border border-slate-200 text-xs"
              >
                취소
              </button>
              <button type="submit" className="px-3 py-1.5 rounded-lg bg-indigo-600 text-white text-xs font-medium">
                생성 및 본문 임베드
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
};
