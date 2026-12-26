import React, { useMemo, useState } from 'react';
import {
  DndContext,
  DragEndEvent,
  PointerSensor,
  closestCorners,
  useDroppable,
  useSensor,
  useSensors,
} from '@dnd-kit/core';
import { SortableContext, useSortable, verticalListSortingStrategy } from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import { Calendar, CheckSquare, FileText, Layers, MessageSquare, Play, Plus, CheckCircle2, ShieldAlert } from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import { extractErrorMessage } from '../api/client';
import type {
  IssuePriority,
  IssueSummary,
  IssueTaskOverview,
  IssueType,
  Project,
  Space,
  Sprint,
  WorkflowStatus,
  WorkspaceMember,
} from '../types/nexus';

const PRIORITY_STYLE: Record<IssuePriority, string> = {
  HIGHEST: 'bg-red-100 text-red-700',
  HIGH: 'bg-orange-100 text-orange-700',
  MEDIUM: 'bg-amber-100 text-amber-700',
  LOW: 'bg-sky-100 text-sky-700',
  LOWEST: 'bg-slate-100 text-slate-600',
};

const SortableIssueCard: React.FC<{
  issue: IssueSummary;
  overview?: IssueTaskOverview;
  onOpen: (issueKey: string) => void;
}> = ({ issue, overview, onOpen }) => {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: `issue-${issue.id}`,
    data: { issue },
  });

  const style = {
    transform: CSS.Transform.toString(transform),
    transition,
  };

  const todayStr = new Date().toISOString().slice(0, 10);
  const isOverdue = Boolean(
    overview?.dueDate && overview.dueDate < todayStr && issue.statusCategory !== 'DONE'
  );

  return (
    <div
      ref={setNodeRef}
      style={style}
      {...attributes}
      {...listeners}
      onClick={() => onOpen(issue.issueKey)}
      className={`p-3 rounded-lg bg-white border border-slate-200 shadow-sm hover:border-blue-400 cursor-grab active:cursor-grabbing transition select-none ${
        isDragging ? 'opacity-60 ring-2 ring-blue-500' : ''
      }`}
    >
      <div className="flex items-center justify-between gap-2 mb-1.5">
        <div className="flex items-center gap-1.5">
          <span className="text-[11px] font-mono font-semibold text-blue-700">{issue.issueKey}</span>
          {overview && overview.openBlockerCount > 0 && (
            <span
              className="inline-flex items-center gap-0.5 text-[10px] px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 font-semibold"
              title="완료되지 않은 선행 블로킹 이슈가 있습니다"
            >
              <ShieldAlert className="w-3 h-3" />
              {overview.openBlockerCount}
            </span>
          )}
        </div>
        <span className={`text-[10px] font-semibold px-1.5 py-0.5 rounded ${PRIORITY_STYLE[issue.priority]}`}>
          {issue.priority}
        </span>
      </div>

      {overview && overview.labels.length > 0 && (
        <div className="flex flex-wrap gap-1 mb-1.5">
          {overview.labels.map((lbl) => (
            <span
              key={lbl.id}
              className="text-[10px] font-medium px-1.5 py-0.5 rounded text-white"
              style={{ backgroundColor: lbl.color }}
            >
              {lbl.name}
            </span>
          ))}
        </div>
      )}

      <p className="text-sm font-medium text-slate-800 leading-snug line-clamp-2 mb-2.5">{issue.title}</p>

      <div className="flex flex-wrap items-center justify-between gap-1 text-xs text-slate-500">
        <div className="flex flex-wrap items-center gap-1.5">
          <span className="px-1.5 py-0.5 rounded bg-slate-100 text-[10px] font-medium">{issue.issueType}</span>
          {overview?.dueDate && (
            <span
              className={`inline-flex items-center gap-0.5 text-[10px] px-1.5 py-0.5 rounded ${
                isOverdue ? 'bg-red-100 text-red-700 font-semibold' : 'bg-slate-100 text-slate-600'
              }`}
            >
              <Calendar className="w-2.5 h-2.5" />
              {overview.dueDate.slice(5)}
            </span>
          )}
          {overview && overview.checklistTotal > 0 && (
            <span className="inline-flex items-center gap-0.5 text-[10px] px-1.5 py-0.5 rounded bg-slate-100 text-slate-600">
              <CheckSquare className="w-2.5 h-2.5" />
              {overview.checklistDone}/{overview.checklistTotal}
            </span>
          )}
          {overview && overview.subtaskTotal > 0 && (
            <span className="text-[10px] px-1.5 py-0.5 rounded bg-indigo-50 text-indigo-700 font-medium">
              하위 {overview.subtaskDone}/{overview.subtaskTotal}
            </span>
          )}
          {issue.commentCount > 0 && (
            <span className="flex items-center gap-0.5 text-[11px]">
              <MessageSquare className="w-3 h-3" />
              {issue.commentCount}
            </span>
          )}
        </div>
        {issue.assigneeName ? (
          <span
            className="w-6 h-6 rounded-full text-white text-[11px] font-semibold flex items-center justify-center shrink-0"
            style={{ backgroundColor: issue.assigneeAvatarColor || '#4F46E5' }}
            title={issue.assigneeName}
          >
            {issue.assigneeName.slice(0, 1)}
          </span>
        ) : (
          <span className="text-[11px] text-slate-400">미배정</span>
        )}
      </div>
    </div>
  );
};

const KanbanColumn: React.FC<{
  status: WorkflowStatus;
  issues: IssueSummary[];
  overviewMap: Record<number, IssueTaskOverview>;
  onOpenIssue: (issueKey: string) => void;
}> = ({ status, issues, overviewMap, onOpenIssue }) => {
  const { setNodeRef, isOver } = useDroppable({
    id: `col-${status.id}`,
    data: { statusId: status.id },
  });

  return (
    <div
      ref={setNodeRef}
      className={`w-72 shrink-0 rounded-xl p-3 flex flex-col max-h-[calc(100vh-230px)] border transition ${
        isOver ? 'bg-blue-50/70 border-blue-300' : 'bg-slate-100/90 border-slate-200'
      }`}
    >
      <div className="flex items-center justify-between mb-3 px-1">
        <div className="flex items-center gap-2">
          <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: status.color }} />
          <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-700">{status.name}</h3>
        </div>
        <span className="text-xs font-semibold text-slate-500 bg-white px-2 py-0.5 rounded-full border border-slate-200">
          {issues.length}
        </span>
      </div>

      <SortableContext items={issues.map((i) => `issue-${i.id}`)} strategy={verticalListSortingStrategy}>
        <div className="space-y-2.5 overflow-y-auto pr-0.5 flex-1 min-h-[80px]">
          {issues.map((issue) => (
            <SortableIssueCard
              key={issue.id}
              issue={issue}
              overview={overviewMap[issue.id]}
              onOpen={onOpenIssue}
            />
          ))}
        </div>
      </SortableContext>
    </div>
  );
};

interface WorkBoardViewProps {
  workspaceId: number;
  project: Project;
  sprints: Sprint[];
  issues: IssueSummary[];
  taskOverviews: IssueTaskOverview[];
  spaces: Space[];
  members: WorkspaceMember[];
  mode: 'board' | 'backlog';
  onRefresh: () => void;
  onOpenIssue: (issueKey: string) => void;
  onReleaseNotesCreated: (spaceId: number, pageId: number) => void;
}

export const WorkBoardView: React.FC<WorkBoardViewProps> = ({
  workspaceId,
  project,
  sprints,
  issues,
  taskOverviews,
  spaces,
  members,
  mode,
  onRefresh,
  onOpenIssue,
  onReleaseNotesCreated,
}) => {
  const [newIssueTitle, setNewIssueTitle] = useState('');
  const [newIssueType, setNewIssueType] = useState<IssueType>('TASK');
  const [newIssueAssigneeId, setNewIssueAssigneeId] = useState<string>('');
  const [newSprintName, setNewSprintName] = useState('');
  const [newColumnName, setNewColumnName] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 6 } }));

  const overviewMap = useMemo(() => {
    const map: Record<number, IssueTaskOverview> = {};
    taskOverviews.forEach((ov) => {
      map[ov.issueId] = ov;
    });
    return map;
  }, [taskOverviews]);

  const activeSprint = useMemo(
    () => sprints.find((sp) => sp.state === 'ACTIVE') ?? null,
    [sprints]
  );

  const boardIssues = useMemo(() => {
    if (!activeSprint) {
      return issues;
    }
    return issues.filter((i) => i.sprintId === activeSprint.id);
  }, [issues, activeSprint]);

  const issuesByStatus = useMemo(() => {
    const grouped: Record<number, IssueSummary[]> = {};
    project.statuses.forEach((st) => {
      grouped[st.id] = [];
    });
    boardIssues.forEach((iss) => {
      if (!grouped[iss.statusId]) {
        grouped[iss.statusId] = [];
      }
      grouped[iss.statusId].push(iss);
    });
    return grouped;
  }, [boardIssues, project.statuses]);

  const handleDragEnd = async (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over) {
      return;
    }
    const activeStr = String(active.id);
    const overStr = String(over.id);
    if (activeStr === overStr || !activeStr.startsWith('issue-')) {
      return;
    }

    const draggedId = Number(activeStr.slice(6));
    const draggedIssue = boardIssues.find((i) => i.id === draggedId);
    if (!draggedIssue) {
      return;
    }

    let targetStatusId = draggedIssue.statusId;
    let prevIssueId: number | null = null;
    let nextIssueId: number | null = null;

    if (overStr.startsWith('col-')) {
      targetStatusId = Number(overStr.slice(4));
      const destList = (issuesByStatus[targetStatusId] ?? []).filter((i) => i.id !== draggedId);
      prevIssueId = destList.length > 0 ? destList[destList.length - 1].id : null;
      nextIssueId = null;
    } else if (overStr.startsWith('issue-')) {
      const overId = Number(overStr.slice(6));
      const overIssue = boardIssues.find((i) => i.id === overId);
      if (!overIssue) {
        return;
      }
      targetStatusId = overIssue.statusId;
      const origDestList = issuesByStatus[targetStatusId] ?? [];
      const filtered = origDestList.filter((i) => i.id !== draggedId);
      const overFilteredIdx = filtered.findIndex((i) => i.id === overId);
      const sameColumn = draggedIssue.statusId === targetStatusId;
      const oldIdx = origDestList.findIndex((i) => i.id === draggedId);
      const overOrigIdx = origDestList.findIndex((i) => i.id === overId);

      if (sameColumn && oldIdx < overOrigIdx) {
        prevIssueId = overId;
        nextIssueId = filtered[overFilteredIdx + 1]?.id ?? null;
      } else {
        prevIssueId = overFilteredIdx > 0 ? filtered[overFilteredIdx - 1].id : null;
        nextIssueId = overId;
      }
    }

    try {
      setErrorMsg(null);
      await nexusApi.moveIssue(workspaceId, project.id, draggedId, {
        targetStatusId,
        prevIssueId,
        nextIssueId,
      });
      onRefresh();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleCreateIssue = async (e: React.FormEvent, targetSprintId: number | null) => {
    e.preventDefault();
    if (!newIssueTitle.trim()) {
      return;
    }
    try {
      setErrorMsg(null);
      await nexusApi.createIssue(workspaceId, project.id, {
        title: newIssueTitle.trim(),
        issueType: newIssueType,
        sprintId: targetSprintId,
        assigneeId: newIssueAssigneeId ? Number(newIssueAssigneeId) : null,
      });
      setNewIssueTitle('');
      onRefresh();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleCreateSprint = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newSprintName.trim()) {
      return;
    }
    try {
      setErrorMsg(null);
      await nexusApi.createSprint(workspaceId, project.id, { name: newSprintName.trim() });
      setNewSprintName('');
      onRefresh();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleAddColumn = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newColumnName.trim()) {
      return;
    }
    try {
      setErrorMsg(null);
      await nexusApi.addWorkflowStatus(workspaceId, project.id, {
        name: newColumnName.trim(),
        category: 'IN_PROGRESS',
      });
      setNewColumnName('');
      onRefresh();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  if (mode === 'backlog') {
    const backlogIssues = issues.filter((i) => !i.sprintId);
    return (
      <div className="space-y-6">
        {errorMsg && (
          <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">{errorMsg}</div>
        )}

        <div className="flex flex-wrap items-center justify-between gap-3 bg-white p-4 rounded-xl border border-slate-200">
          <div>
            <h2 className="text-base font-bold text-slate-900">{project.name} ({project.projectKey}) 백로그 & 스프린트</h2>
            <p className="text-xs text-slate-500">스프린트 계획, 시작/종료(미완료 이슈 자동 이관) 및 백로그 배정을 관리합니다.</p>
          </div>
          <form onSubmit={handleCreateSprint} className="flex items-center gap-2">
            <input
              type="text"
              value={newSprintName}
              onChange={(e) => setNewSprintName(e.target.value)}
              placeholder="새 스프린트 이름"
              className="text-xs border border-slate-200 rounded-lg px-3 py-1.5 outline-none focus:border-blue-500"
            />
            <button
              type="submit"
              className="px-3 py-1.5 rounded-lg bg-slate-800 text-white text-xs font-medium hover:bg-slate-900 flex items-center gap-1"
            >
              <Plus className="w-3.5 h-3.5" />
              스프린트 생성
            </button>
          </form>
        </div>

        <div className="space-y-4">
          {sprints
            .filter((s) => s.state !== 'CLOSED')
            .map((sprint) => {
              const sprintItems = issues.filter((i) => i.sprintId === sprint.id);
              const nextPlanned = sprints.find((s) => s.state === 'PLANNED' && s.id !== sprint.id);
              return (
                <div key={sprint.id} className="rounded-xl bg-white border border-slate-200 p-4 space-y-3">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <span className="font-semibold text-sm text-slate-900">{sprint.name}</span>
                      <span
                        className={`text-[11px] px-2 py-0.5 rounded-full font-medium ${
                          sprint.state === 'ACTIVE'
                            ? 'bg-blue-100 text-blue-700'
                            : 'bg-slate-100 text-slate-600'
                        }`}
                      >
                        {sprint.state}
                      </span>
                      <span className="text-xs text-slate-400">({sprintItems.length}건)</span>
                    </div>
                    {sprint.state === 'PLANNED' && (
                      <button
                        type="button"
                        onClick={async () => {
                          try {
                            setErrorMsg(null);
                            await nexusApi.startSprint(workspaceId, project.id, sprint.id);
                            onRefresh();
                          } catch (err) {
                            setErrorMsg(extractErrorMessage(err));
                          }
                        }}
                        className="px-3 py-1 rounded-lg bg-blue-600 text-white text-xs font-medium hover:bg-blue-700 flex items-center gap-1"
                      >
                        <Play className="w-3 h-3" />
                        스프린트 시작
                      </button>
                    )}
                    {sprint.state === 'ACTIVE' && (
                      <div className="flex items-center gap-2">
                        {spaces.length > 0 && (
                          <button
                            type="button"
                            onClick={async () => {
                              try {
                                setErrorMsg(null);
                                const page = await nexusApi.generateReleaseNotes(workspaceId, {
                                  spaceId: spaces[0].id,
                                  sprintId: sprint.id,
                                });
                                onReleaseNotesCreated(page.spaceId, page.id);
                              } catch (err) {
                                setErrorMsg(extractErrorMessage(err));
                              }
                            }}
                            className="px-3 py-1 rounded-lg bg-slate-100 text-slate-700 hover:bg-slate-200 text-xs font-medium flex items-center gap-1"
                          >
                            <FileText className="w-3.5 h-3.5 text-emerald-600" />
                            릴리즈 노트 위키 생성
                          </button>
                        )}
                        <button
                          type="button"
                          onClick={async () => {
                            try {
                              setErrorMsg(null);
                              await nexusApi.closeSprint(
                                workspaceId,
                                project.id,
                                sprint.id,
                                nextPlanned ? nextPlanned.id : null
                              );
                              onRefresh();
                            } catch (err) {
                              setErrorMsg(extractErrorMessage(err));
                            }
                          }}
                          className="px-3 py-1 rounded-lg bg-emerald-600 text-white text-xs font-medium hover:bg-emerald-700 flex items-center gap-1"
                        >
                          <CheckCircle2 className="w-3.5 h-3.5" />
                          스프린트 완료 {nextPlanned ? `(미완료 → ${nextPlanned.name})` : '(미완료 → 백로그)'}
                        </button>
                      </div>
                    )}
                  </div>

                  <div className="divide-y divide-slate-100 border border-slate-100 rounded-lg">
                    {sprintItems.length === 0 ? (
                      <div className="p-3 text-xs text-slate-400">이 스프린트에 배정된 이슈가 없습니다.</div>
                    ) : (
                      sprintItems.map((iss) => (
                        <div
                          key={iss.id}
                          className="flex items-center justify-between px-3 py-2 hover:bg-slate-50 text-xs"
                        >
                          <button
                            type="button"
                            onClick={() => onOpenIssue(iss.issueKey)}
                            className="flex items-center gap-2.5 text-left min-w-0 flex-1"
                          >
                            <span className="font-mono font-semibold text-blue-700 shrink-0">{iss.issueKey}</span>
                            <span className="text-slate-800 font-medium truncate">{iss.title}</span>
                          </button>
                          <div className="flex items-center gap-2 shrink-0">
                            <span
                              className="px-2 py-0.5 rounded-full text-white text-[11px]"
                              style={{ backgroundColor: iss.statusColor }}
                            >
                              {iss.statusName}
                            </span>
                            <button
                              type="button"
                              onClick={async () => {
                                await nexusApi.moveIssue(workspaceId, project.id, iss.id, {
                                  updateSprint: true,
                                  targetSprintId: null,
                                });
                                onRefresh();
                              }}
                              className="text-slate-400 hover:text-slate-700"
                            >
                              백로그로 이동
                            </button>
                          </div>
                        </div>
                      ))
                    )}
                  </div>
                </div>
              );
            })}

          <div className="rounded-xl bg-white border border-slate-200 p-4 space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Layers className="w-4 h-4 text-slate-500" />
                <span className="font-semibold text-sm text-slate-900">백로그 ({backlogIssues.length}건)</span>
              </div>
            </div>

            <form onSubmit={(e) => void handleCreateIssue(e, null)} className="flex flex-wrap gap-2">
              <input
                type="text"
                value={newIssueTitle}
                onChange={(e) => setNewIssueTitle(e.target.value)}
                placeholder="백로그 이슈 제목 입력..."
                className="flex-1 min-w-[200px] text-xs border border-slate-200 rounded-lg px-3 py-1.5 outline-none focus:border-blue-500"
              />
              <select
                value={newIssueType}
                onChange={(e) => setNewIssueType(e.target.value as IssueType)}
                className="text-xs border border-slate-200 rounded-lg px-2 py-1.5"
              >
                {(['TASK', 'STORY', 'BUG', 'EPIC'] as IssueType[]).map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </select>
              <button
                type="submit"
                className="px-3 py-1.5 rounded-lg bg-blue-600 text-white text-xs font-medium hover:bg-blue-700"
              >
                + 백로그 추가
              </button>
            </form>

            <div className="divide-y divide-slate-100 border border-slate-100 rounded-lg">
              {backlogIssues.map((iss) => (
                <div key={iss.id} className="flex items-center justify-between px-3 py-2 hover:bg-slate-50 text-xs">
                  <button
                    type="button"
                    onClick={() => onOpenIssue(iss.issueKey)}
                    className="flex items-center gap-2.5 text-left min-w-0 flex-1"
                  >
                    <span className="font-mono font-semibold text-blue-700 shrink-0">{iss.issueKey}</span>
                    <span className="text-slate-800 font-medium truncate">{iss.title}</span>
                  </button>
                  <select
                    value=""
                    onChange={async (e) => {
                      if (!e.target.value) {
                        return;
                      }
                      await nexusApi.moveIssue(workspaceId, project.id, iss.id, {
                        updateSprint: true,
                        targetSprintId: Number(e.target.value),
                      });
                      onRefresh();
                    }}
                    className="text-xs border border-slate-200 rounded px-2 py-1 text-slate-600"
                  >
                    <option value="">스프린트에 배정...</option>
                    {sprints
                      .filter((s) => s.state !== 'CLOSED')
                      .map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.name}
                        </option>
                      ))}
                  </select>
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {errorMsg && (
        <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">{errorMsg}</div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3 bg-white p-4 rounded-xl border border-slate-200">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-base font-bold text-slate-900">
              {project.name} ({project.projectKey}) 칸반 보드
            </h2>
            {activeSprint && (
              <span className="text-xs px-2.5 py-0.5 rounded-full bg-blue-100 text-blue-700 font-medium">
                {activeSprint.name}
              </span>
            )}
          </div>
          <p className="text-xs text-slate-500 mt-0.5">
            카드를 드래그해 상태 컬럼과 순서를 변경하세요. (LexoRank O(1) 부분 정렬 키 실시간 반영)
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <form onSubmit={(e) => void handleCreateIssue(e, activeSprint ? activeSprint.id : null)} className="flex items-center gap-1.5">
            <input
              type="text"
              value={newIssueTitle}
              onChange={(e) => setNewIssueTitle(e.target.value)}
              placeholder="새 이슈 제목..."
              className="text-xs border border-slate-200 rounded-lg px-3 py-1.5 w-48 outline-none focus:border-blue-500"
            />
            <select
              value={newIssueType}
              onChange={(e) => setNewIssueType(e.target.value as IssueType)}
              className="text-xs border border-slate-200 rounded-lg px-2 py-1.5"
            >
              {(['TASK', 'STORY', 'BUG'] as IssueType[]).map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
            <select
              value={newIssueAssigneeId}
              onChange={(e) => setNewIssueAssigneeId(e.target.value)}
              className="text-xs border border-slate-200 rounded-lg px-2 py-1.5"
            >
              <option value="">담당자 없음</option>
              {members.map((m) => (
                <option key={m.userId} value={m.userId}>
                  {m.displayName}
                </option>
              ))}
            </select>
            <button
              type="submit"
              className="px-3 py-1.5 rounded-lg bg-blue-600 text-white text-xs font-medium hover:bg-blue-700 flex items-center gap-1"
            >
              <Plus className="w-3.5 h-3.5" />
              이슈 생성
            </button>
          </form>

          <form onSubmit={handleAddColumn} className="flex items-center gap-1">
            <input
              type="text"
              value={newColumnName}
              onChange={(e) => setNewColumnName(e.target.value)}
              placeholder="+ 컬럼명"
              className="text-xs border border-slate-200 rounded-lg px-2.5 py-1.5 w-28 outline-none focus:border-blue-500"
            />
            <button
              type="submit"
              className="px-2.5 py-1.5 rounded-lg border border-slate-200 text-xs text-slate-600 hover:bg-slate-50"
            >
              컬럼 추가
            </button>
          </form>
        </div>
      </div>

      <DndContext sensors={sensors} collisionDetection={closestCorners} onDragEnd={handleDragEnd}>
        <div className="flex gap-4 overflow-x-auto pb-4">
          {project.statuses.map((status) => (
            <KanbanColumn
              key={status.id}
              status={status}
              issues={issuesByStatus[status.id] ?? []}
              overviewMap={overviewMap}
              onOpenIssue={onOpenIssue}
            />
          ))}
        </div>
      </DndContext>
    </div>
  );
};
