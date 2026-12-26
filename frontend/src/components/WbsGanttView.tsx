import React, { useMemo, useState } from 'react';
import {
  Bug,
  Calendar,
  CheckSquare,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  Layers,
  ShieldAlert,
  Zap,
} from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import type { IssueType, Project, WbsGanttItem } from '../types/nexus';

interface WbsGanttViewProps {
  workspaceId: number;
  items: WbsGanttItem[];
  projects: Project[];
  selectedProjectId: number | null;
  onSelectProjectId: (projectId: number | null) => void;
  onOpenIssue: (issueKey: string) => void;
  onRefresh: () => void;
}

interface TreeRow {
  wbsCode: string;
  depth: number;
  hasChildren: boolean;
  item: WbsGanttItem;
}

const BAR_COLORS: Record<IssueType, string> = {
  EPIC: 'bg-purple-600',
  STORY: 'bg-emerald-600',
  TASK: 'bg-blue-600',
  BUG: 'bg-red-600',
  SUBTASK: 'bg-sky-500',
};

const renderTypeBadge = (type: IssueType) => {
  switch (type) {
    case 'EPIC':
      return <Zap className="w-3.5 h-3.5 text-purple-600 shrink-0" />;
    case 'STORY':
      return <Layers className="w-3.5 h-3.5 text-emerald-600 shrink-0" />;
    case 'BUG':
      return <Bug className="w-3.5 h-3.5 text-red-600 shrink-0" />;
    case 'SUBTASK':
      return <CheckSquare className="w-3.5 h-3.5 text-sky-500 shrink-0" />;
    default:
      return <CheckSquare className="w-3.5 h-3.5 text-blue-600 shrink-0" />;
  }
};

const toIsoDate = (date: Date): string => {
  const yyyy = date.getFullYear();
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
};

const parseLocalDate = (raw: string): Date => {
  const [y, m, d] = raw.split('-').map(Number);
  return new Date(y, m - 1, d);
};

const diffDays = (startIso: string, endIso: string): number => {
  const msPerDay = 24 * 60 * 60 * 1000;
  return Math.round(
    (parseLocalDate(endIso).getTime() - parseLocalDate(startIso).getTime()) / msPerDay
  );
};

export const WbsGanttView: React.FC<WbsGanttViewProps> = ({
  workspaceId,
  items,
  projects,
  selectedProjectId,
  onSelectProjectId,
  onOpenIssue,
  onRefresh,
}) => {
  const [collapsedIds, setCollapsedIds] = useState<Set<number>>(new Set());
  const [zoomUnit, setZoomUnit] = useState<'DAY' | 'WEEK'>('DAY');
  const [windowOffsetDays, setWindowOffsetDays] = useState(-5);

  const visibleDaysCount = zoomUnit === 'DAY' ? 28 : 42;
  const colWidthPx = zoomUnit === 'DAY' ? 32 : 20;

  const todayDate = useMemo(() => {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), now.getDate());
  }, []);
  const todayIso = toIsoDate(todayDate);

  const timelineDays = useMemo(() => {
    const days: { iso: string; dayOfMonth: number; dayOfWeek: string; isWeekend: boolean; weekLabel: string }[] =
      [];
    const dayLabels = ['일', '월', '화', '수', '목', '금', '토'];
    for (let i = 0; i < visibleDaysCount; i++) {
      const current = new Date(todayDate);
      current.setDate(todayDate.getDate() + windowOffsetDays + i);
      const dow = current.getDay();
      days.push({
        iso: toIsoDate(current),
        dayOfMonth: current.getDate(),
        dayOfWeek: dayLabels[dow],
        isWeekend: dow === 0 || dow === 6,
        weekLabel: `${current.getMonth() + 1}/${current.getDate()}`,
      });
    }
    return days;
  }, [todayDate, windowOffsetDays, visibleDaysCount]);

  const treeRows = useMemo(() => {
    const byId = new Map<number, WbsGanttItem>();
    const childrenMap = new Map<number, WbsGanttItem[]>();
    for (const item of items) {
      byId.set(item.id, item);
    }
    const roots: WbsGanttItem[] = [];
    for (const item of items) {
      if (item.parentIssueId && byId.has(item.parentIssueId)) {
        const list = childrenMap.get(item.parentIssueId) ?? [];
        list.push(item);
        childrenMap.set(item.parentIssueId, list);
      } else {
        roots.push(item);
      }
    }

    const flattened: TreeRow[] = [];
    const visited = new Set<number>();

    const walk = (node: WbsGanttItem, code: string, depth: number) => {
      if (visited.has(node.id)) {
        return;
      }
      visited.add(node.id);
      const children = childrenMap.get(node.id) ?? [];
      flattened.push({
        wbsCode: code,
        depth,
        hasChildren: children.length > 0,
        item: node,
      });
      if (!collapsedIds.has(node.id)) {
        children.forEach((child, idx) => {
          walk(child, `${code}-${idx + 1}`, depth + 1);
        });
      }
    };

    roots.forEach((root, idx) => walk(root, String(idx + 1), 0));
    return flattened;
  }, [items, collapsedIds]);

  const toggleCollapse = (id: number) => {
    setCollapsedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
  };

  const handleScheduleEdit = async (
    row: WbsGanttItem,
    nextStart: string | null,
    nextDue: string | null
  ) => {
    await nexusApi.updateIssue(workspaceId, row.projectId, row.id, {
      startDate: nextStart || null,
      dueDate: nextDue || null,
      updateSchedule: true,
    });
    onRefresh();
  };

  const windowStartIso = timelineDays[0]?.iso ?? todayIso;
  const totalGridWidth = timelineDays.length * colWidthPx;
  const todayIndex = timelineDays.findIndex((d) => d.iso === todayIso);

  return (
    <div className="space-y-3">
      <div className="bg-white rounded-lg border border-slate-200 px-4 py-3 flex flex-wrap items-center justify-between gap-3 shadow-sm">
        <div className="flex items-center gap-3 flex-wrap">
          <h1 className="text-base font-bold text-slate-900 flex items-center gap-2">
            <Calendar className="w-4 h-4 text-indigo-600" />
            WBS Gantt-Chart
          </h1>
          <select
            value={selectedProjectId ?? ''}
            onChange={(e) => onSelectProjectId(e.target.value ? Number(e.target.value) : null)}
            className="text-xs border border-slate-200 rounded-md px-2.5 py-1.5 bg-slate-50 font-medium"
          >
            <option value="">전체 프로젝트 WBS</option>
            {projects.map((p) => (
              <option key={p.id} value={p.id}>
                [{p.projectKey}] {p.name}
              </option>
            ))}
          </select>
          <span className="text-xs text-slate-500">총 {items.length}개 항목</span>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <button
            type="button"
            onClick={() => setWindowOffsetDays(-5)}
            className="px-2.5 py-1.5 rounded border border-slate-200 hover:bg-slate-50 font-medium"
          >
            오늘
          </button>
          <div className="flex items-center border border-slate-200 rounded overflow-hidden">
            <button
              type="button"
              onClick={() => setWindowOffsetDays((d) => d - 7)}
              className="px-2 py-1.5 hover:bg-slate-100"
              title="이전 1주"
            >
              <ChevronLeft className="w-3.5 h-3.5" />
            </button>
            <button
              type="button"
              onClick={() => setWindowOffsetDays((d) => d + 7)}
              className="px-2 py-1.5 hover:bg-slate-100 border-l border-slate-200"
              title="다음 1주"
            >
              <ChevronRight className="w-3.5 h-3.5" />
            </button>
          </div>
          <div className="flex items-center border border-slate-200 rounded overflow-hidden">
            <button
              type="button"
              onClick={() => setZoomUnit('DAY')}
              className={`px-2.5 py-1.5 font-medium ${
                zoomUnit === 'DAY' ? 'bg-indigo-600 text-white' : 'bg-white text-slate-600'
              }`}
            >
              일 (4주)
            </button>
            <button
              type="button"
              onClick={() => setZoomUnit('WEEK')}
              className={`px-2.5 py-1.5 font-medium border-l border-slate-200 ${
                zoomUnit === 'WEEK' ? 'bg-indigo-600 text-white' : 'bg-white text-slate-600'
              }`}
            >
              주 (6주)
            </button>
          </div>
        </div>
      </div>

      <div className="bg-white rounded-lg border border-slate-200 shadow-sm overflow-x-auto">
        <div className="min-w-[1260px]">
          <div className="flex border-b border-slate-300 bg-slate-50 text-[11px] font-semibold text-slate-600">
            <div className="w-[690px] shrink-0 grid grid-cols-12 border-r border-slate-300 items-center">
              <div className="col-span-1 py-2.5 px-2 border-r border-slate-200">#</div>
              <div className="col-span-4 py-2.5 px-2 border-r border-slate-200">프로젝트 / 계층 / 이슈</div>
              <div className="col-span-2 py-2.5 px-2 border-r border-slate-200">담당자</div>
              <div className="col-span-2 py-2.5 px-2 border-r border-slate-200">시작일</div>
              <div className="col-span-2 py-2.5 px-2 border-r border-slate-200">완료일</div>
              <div className="col-span-1 py-2.5 px-1.5 text-right">완료%</div>
            </div>

            <div className="relative flex" style={{ width: `${totalGridWidth}px` }}>
              {timelineDays.map((day) => (
                <div
                  key={day.iso}
                  style={{ width: `${colWidthPx}px` }}
                  className={`shrink-0 border-r border-slate-200 text-center py-1 ${
                    day.iso === todayIso
                      ? 'bg-emerald-100 text-emerald-900 font-bold'
                      : day.isWeekend
                        ? 'bg-rose-50/70 text-rose-500'
                        : 'text-slate-600'
                  }`}
                >
                  <div className="text-[10px] leading-tight">{day.dayOfMonth}</div>
                  <div className="text-[9px] leading-tight">{day.dayOfWeek}</div>
                </div>
              ))}
            </div>
          </div>

          {treeRows.length === 0 ? (
            <div className="py-12 text-center text-xs text-slate-400">
              표시할 WBS 항목이 없습니다. 상단 '만들기' 버튼으로 이슈를 추가해 주세요.
            </div>
          ) : (
            <div className="divide-y divide-slate-100">
              {treeRows.map((node) => {
                const { item } = node;
                const effectiveStart = item.startDate ?? item.dueDate ?? item.createdAt.slice(0, 10);
                const effectiveEnd = item.dueDate ?? item.startDate ?? item.createdAt.slice(0, 10);
                const offsetStart = diffDays(windowStartIso, effectiveStart);
                const spanDays = Math.max(1, diffDays(effectiveStart, effectiveEnd) + 1);
                const barLeft = offsetStart * colWidthPx;
                const barWidth = Math.max(colWidthPx, spanDays * colWidthPx);
                const hasExplicitSchedule = Boolean(item.startDate || item.dueDate);

                return (
                  <div key={item.id} className="flex hover:bg-blue-50/30 transition text-xs h-10">
                    <div className="w-[690px] shrink-0 grid grid-cols-12 border-r border-slate-300 items-center">
                      <div className="col-span-1 px-2 text-[11px] font-mono text-slate-500 border-r border-slate-100 h-full flex items-center truncate">
                        {node.wbsCode}
                      </div>

                      <div
                        className="col-span-4 px-2 border-r border-slate-100 h-full flex items-center gap-1 min-w-0"
                        style={{ paddingLeft: `${8 + node.depth * 14}px` }}
                      >
                        {node.hasChildren ? (
                          <button
                            type="button"
                            onClick={() => toggleCollapse(item.id)}
                            className="p-0.5 rounded hover:bg-slate-200 text-slate-500 shrink-0"
                          >
                            {collapsedIds.has(item.id) ? (
                              <ChevronDown className="w-3 h-3" />
                            ) : (
                              <ChevronUp className="w-3 h-3" />
                            )}
                          </button>
                        ) : (
                          <span className="w-4 shrink-0" />
                        )}
                        {renderTypeBadge(item.issueType)}
                        <button
                          type="button"
                          onClick={() => onOpenIssue(item.issueKey)}
                          className="text-left truncate font-medium text-blue-700 hover:underline flex items-center gap-1 min-w-0"
                          title={`${item.issueKey} ${item.title}`}
                        >
                          <span className="font-mono text-[10px] text-slate-400 shrink-0">
                            {item.issueKey}
                          </span>
                          <span className="truncate">{item.title}</span>
                        </button>
                        {item.openBlockerCount > 0 && (
                          <span title="블로커 있음" className="inline-flex shrink-0">
                            <ShieldAlert className="w-3 h-3 text-amber-600" />
                          </span>
                        )}
                      </div>

                      <div className="col-span-2 px-2 border-r border-slate-100 h-full flex items-center truncate text-slate-600">
                        {item.assigneeName ?? '미배정'}
                      </div>

                      <div className="col-span-2 px-1.5 border-r border-slate-100 h-full flex items-center">
                        <input
                          type="date"
                          value={item.startDate ?? ''}
                          onChange={(e) =>
                            void handleScheduleEdit(item, e.target.value || null, item.dueDate)
                          }
                          className="w-full text-[11px] bg-transparent border border-transparent hover:border-slate-200 rounded px-1 py-0.5 text-slate-700"
                        />
                      </div>

                      <div className="col-span-2 px-1.5 border-r border-slate-100 h-full flex items-center">
                        <input
                          type="date"
                          value={item.dueDate ?? ''}
                          onChange={(e) =>
                            void handleScheduleEdit(item, item.startDate, e.target.value || null)
                          }
                          className="w-full text-[11px] bg-transparent border border-transparent hover:border-slate-200 rounded px-1 py-0.5 text-slate-700"
                        />
                      </div>

                      <div className="col-span-1 px-1.5 h-full flex items-center justify-end font-semibold text-slate-700 tabular-nums">
                        {item.progressPercent}%
                      </div>
                    </div>

                    <div
                      className="relative overflow-hidden flex shrink-0"
                      style={{ width: `${totalGridWidth}px` }}
                    >
                      {timelineDays.map((day) => (
                        <div
                          key={day.iso}
                          style={{ width: `${colWidthPx}px` }}
                          className={`shrink-0 h-full border-r border-slate-100 ${
                            day.iso === todayIso
                              ? 'bg-emerald-50/80'
                              : day.isWeekend
                                ? 'bg-slate-50/70'
                                : ''
                          }`}
                        />
                      ))}

                      {todayIndex >= 0 && (
                        <div
                          className="absolute top-0 bottom-0 w-0.5 bg-red-400/70 pointer-events-none z-10"
                          style={{ left: `${todayIndex * colWidthPx + colWidthPx / 2}px` }}
                        />
                      )}

                      <button
                        type="button"
                        onClick={() => onOpenIssue(item.issueKey)}
                        style={{ left: `${barLeft}px`, width: `${barWidth}px` }}
                        className={`absolute top-2 h-6 rounded text-white text-[10px] font-semibold flex items-center px-2 shadow-sm overflow-hidden transition hover:brightness-110 ${
                          hasExplicitSchedule
                            ? BAR_COLORS[item.issueType]
                            : 'bg-slate-400/70 border border-dashed border-slate-600'
                        }`}
                        title={`${item.issueKey} (${effectiveStart} ~ ${effectiveEnd}, 완료 ${item.progressPercent}%)`}
                      >
                        <span
                          className="absolute left-0 top-0 bottom-0 bg-black/20 pointer-events-none"
                          style={{ width: `${item.progressPercent}%` }}
                        />
                        <span className="relative z-10 truncate">
                          {item.issueKey} ({item.progressPercent}%)
                        </span>
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-4 text-[11px] text-slate-500 px-1">
        <span className="inline-flex items-center gap-1.5">
          <span className="w-3 h-2.5 rounded bg-purple-600" />
          EPIC
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="w-3 h-2.5 rounded bg-emerald-600" />
          STORY
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="w-3 h-2.5 rounded bg-blue-600" />
          TASK
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="w-3 h-2.5 rounded bg-sky-500" />
          SUBTASK
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="w-3 h-2.5 rounded bg-slate-400/70 border border-dashed border-slate-600" />
          일정 미설정 (좌측 시작일/완료일 바로 입력 가능)
        </span>
      </div>
    </div>
  );
};
