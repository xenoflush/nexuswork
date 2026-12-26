import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  BarChart3,
  Bug,
  CheckCircle2,
  CheckSquare,
  ChevronLeft,
  ChevronRight,
  Clock,
  Eye,
  Layers,
  PieChart,
  Zap,
} from 'lucide-react';
import type {
  DashboardIssueItem,
  DashboardSummary,
  IssuePriority,
  IssueType,
  Project,
} from '../types/nexus';

interface DashboardViewProps {
  summary: DashboardSummary | undefined;
  projects: Project[];
  selectedProjectId: number | null;
  onSelectProjectId: (projectId: number | null) => void;
  onOpenIssue: (issueKey: string) => void;
  onNavigateExplorer: (filterPreset: 'ALL' | 'ASSIGNED' | 'WATCHING') => void;
}

const CHART_PALETTE = [
  '#4F46E5',
  '#8B5CF6',
  '#06B6D4',
  '#10B981',
  '#F59E0B',
  '#F43F5E',
  '#64748B',
];

const PRIORITY_BADGE: Record<IssuePriority, { label: string; cls: string }> = {
  HIGHEST: { label: '긴급', cls: 'text-red-700 bg-red-100' },
  HIGH: { label: '높음', cls: 'text-orange-700 bg-orange-100' },
  MEDIUM: { label: '보통', cls: 'text-amber-700 bg-amber-100' },
  LOW: { label: '낮음', cls: 'text-sky-700 bg-sky-100' },
  LOWEST: { label: '최하', cls: 'text-slate-600 bg-slate-100' },
};

const renderTypeIcon = (type: IssueType) => {
  switch (type) {
    case 'EPIC':
      return (
        <span title="Epic" className="inline-flex">
          <Zap className="w-3.5 h-3.5 text-purple-600 shrink-0" />
        </span>
      );
    case 'STORY':
      return (
        <span title="Story" className="inline-flex">
          <Layers className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
        </span>
      );
    case 'BUG':
      return (
        <span title="Bug" className="inline-flex">
          <Bug className="w-3.5 h-3.5 text-red-600 shrink-0" />
        </span>
      );
    case 'SUBTASK':
      return (
        <span title="Subtask" className="inline-flex">
          <CheckSquare className="w-3.5 h-3.5 text-sky-500 shrink-0" />
        </span>
      );
    default:
      return (
        <span title="Task" className="inline-flex">
          <CheckSquare className="w-3.5 h-3.5 text-blue-600 shrink-0" />
        </span>
      );
  }
};

const formatDateShort = (iso: string) => {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso.slice(0, 10);
  }
  const yyyy = String(date.getFullYear()).slice(2);
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  return `${yyyy}/${mm}/${dd}`;
};

const PaginatedIssueTable: React.FC<{
  title: string;
  headerColorClass: string;
  items: DashboardIssueItem[];
  showAssignee?: boolean;
  emptyText: string;
  onOpenIssue: (issueKey: string) => void;
}> = ({ title, headerColorClass, items, showAssignee = false, emptyText, onOpenIssue }) => {
  const pageSize = 8;
  const [page, setPage] = useState(1);
  const totalPages = Math.max(1, Math.ceil(items.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const startIdx = (safePage - 1) * pageSize;
  const visible = items.slice(startIdx, startIdx + pageSize);

  return (
    <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
      <div className={`px-4 py-2.5 text-white text-xs font-bold flex items-center justify-between ${headerColorClass}`}>
        <span>{title}</span>
        <span className="bg-white/15 backdrop-blur px-2.5 py-0.5 rounded-full text-[11px] font-semibold">{items.length}건</span>
      </div>
      {items.length === 0 ? (
        <div className="p-4 text-xs text-slate-400 text-center">{emptyText}</div>
      ) : (
        <>
          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-slate-500">
                  <th className="py-2 px-2.5 font-semibold w-8">유형</th>
                  <th className="py-2 px-2 font-semibold w-24">키</th>
                  <th className="py-2 px-2 font-semibold">요약</th>
                  <th className="py-2 px-2 font-semibold w-14">우선</th>
                  <th className="py-2 px-2 font-semibold w-20">상태</th>
                  {showAssignee && <th className="py-2 px-2 font-semibold w-24">담당자</th>}
                  <th className="py-2 px-2 font-semibold w-24">보고자</th>
                  <th className="py-2 px-2.5 font-semibold w-20 text-right">생성일</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {visible.map((item) => {
                  const priorityMeta = PRIORITY_BADGE[item.priority];
                  return (
                    <tr
                      key={item.id}
                      onClick={() => onOpenIssue(item.issueKey)}
                      className="hover:bg-indigo-50/50 cursor-pointer transition"
                    >
                      <td className="py-2 px-2.5">{renderTypeIcon(item.issueType)}</td>
                      <td className="py-2 px-2 font-mono font-semibold text-indigo-700 whitespace-nowrap">
                        {item.issueKey}
                      </td>
                      <td className="py-2 px-2 text-slate-800 font-medium max-w-[260px] truncate">
                        {item.title}
                      </td>
                      <td className="py-2 px-2">
                        <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${priorityMeta.cls}`}>
                          {priorityMeta.label}
                        </span>
                      </td>
                      <td className="py-2 px-2">
                        <span
                          className="inline-block px-2 py-0.5 rounded text-[10px] font-semibold text-white whitespace-nowrap"
                          style={{ backgroundColor: item.statusColor }}
                        >
                          {item.statusName}
                        </span>
                      </td>
                      {showAssignee && (
                        <td className="py-2 px-2 text-slate-600 truncate max-w-[100px]">
                          {item.assigneeName ?? '미배정'}
                        </td>
                      )}
                      <td className="py-2 px-2 text-slate-600 truncate max-w-[100px]">
                        {item.reporterName}
                      </td>
                      <td className="py-2 px-2.5 text-slate-400 text-right whitespace-nowrap">
                        {formatDateShort(item.createdAt)}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <div className="px-3 py-2 bg-slate-50 border-t border-slate-100 flex items-center justify-between text-[11px] text-slate-500">
            <span>
              {items.length}개의 이슈 중 {startIdx + 1}에서 {startIdx + visible.length}까지 표시
            </span>
            {totalPages > 1 && (
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  disabled={safePage <= 1}
                  onClick={() => setPage((p) => Math.max(1, p - 1))}
                  className="p-1 rounded hover:bg-slate-200 disabled:opacity-40"
                >
                  <ChevronLeft className="w-3.5 h-3.5" />
                </button>
                {Array.from({ length: totalPages }, (_, idx) => idx + 1).map((pageNo) => (
                  <button
                    key={pageNo}
                    type="button"
                    onClick={() => setPage(pageNo)}
                    className={`px-2 py-0.5 rounded ${
                      pageNo === safePage
                        ? 'bg-indigo-600 text-white font-semibold'
                        : 'hover:bg-slate-200 text-slate-600'
                    }`}
                  >
                    {pageNo}
                  </button>
                ))}
                <button
                  type="button"
                  disabled={safePage >= totalPages}
                  onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                  className="p-1 rounded hover:bg-slate-200 disabled:opacity-40"
                >
                  <ChevronRight className="w-3.5 h-3.5" />
                </button>
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
};

export const DashboardView: React.FC<DashboardViewProps> = ({
  summary,
  projects,
  selectedProjectId,
  onSelectProjectId,
  onOpenIssue,
  onNavigateExplorer,
}) => {
  const [hoveredSlice, setHoveredSlice] = useState<string | null>(null);
  const [hoveredBarDate, setHoveredBarDate] = useState<string | null>(null);

  const donutSegments = useMemo(() => {
    const stats = summary?.assigneeStats ?? [];
    const total = summary?.totalCount ?? 0;
    if (total === 0 || stats.length === 0) {
      return [];
    }
    const radius = 58;
    const circumference = 2 * Math.PI * radius;
    let cumulativeFraction = 0;

    return stats.map((item, idx) => {
      const fraction = item.count / total;
      const strokeLength = fraction * circumference;
      const dashOffset = -cumulativeFraction * circumference;
      cumulativeFraction += fraction;
      return {
        ...item,
        color: CHART_PALETTE[idx % CHART_PALETTE.length],
        circumference,
        strokeLength,
        dashOffset,
      };
    });
  }, [summary]);

  const maxBarMetric = useMemo(() => {
    const points = summary?.resolutionTrend ?? [];
    if (points.length === 0) {
      return 1;
    }
    return Math.max(
      1,
      ...points.map((pt) => Math.max(pt.resolvedCount, pt.avgResolutionDays))
    );
  }, [summary]);

  if (!summary) {
    return (
      <div className="bg-white rounded-xl border border-slate-200 p-10 text-center text-sm text-slate-500">
        대시보드 통계를 불러오는 중입니다...
      </div>
    );
  }

  const activeSlice = donutSegments.find((s) => s.displayName === hoveredSlice) ?? null;

  return (
    <div className="space-y-5">
      <div className="bg-white rounded-2xl border border-slate-200/80 px-5 py-3.5 flex flex-wrap items-center justify-between gap-3 shadow-sm">
        <div className="flex items-center gap-3">
          <h1 className="text-lg font-extrabold tracking-tight text-slate-900">NexusWork 대시보드</h1>
          <select
            value={selectedProjectId ?? ''}
            onChange={(e) => onSelectProjectId(e.target.value ? Number(e.target.value) : null)}
            className="text-xs border border-slate-200 rounded-lg px-3 py-1.5 bg-slate-50 font-medium text-slate-700 focus:border-indigo-500 outline-none"
          >
            <option value="">전체 프로젝트 합산</option>
            {projects.map((p) => (
              <option key={p.id} value={p.id}>
                [{p.projectKey}] {p.name}
              </option>
            ))}
          </select>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs">
          <button
            type="button"
            onClick={() => onNavigateExplorer('ALL')}
            className="px-3 py-1 rounded-full bg-slate-100 hover:bg-slate-200 text-slate-700 font-semibold transition"
          >
            전체 {summary.totalCount}건
          </button>
          <span className="px-3 py-1 rounded-full bg-indigo-50 text-indigo-700 font-semibold inline-flex items-center gap-1">
            <Clock className="w-3.5 h-3.5" />
            진행 중 {summary.inProgressCount}건
          </span>
          <span className="px-3 py-1 rounded-full bg-emerald-50 text-emerald-700 font-semibold inline-flex items-center gap-1">
            <CheckCircle2 className="w-3.5 h-3.5" />
            완료 {summary.doneCount}건
          </span>
          {summary.overdueCount > 0 && (
            <span className="px-3 py-1 rounded-full bg-red-50 text-red-700 font-semibold inline-flex items-center gap-1">
              <AlertTriangle className="w-3.5 h-3.5" />
              마감 경과 {summary.overdueCount}건
            </span>
          )}
        </div>
      </div>

      <div className="grid grid-cols-1 xl:grid-cols-12 gap-5 items-start">
        <div className="xl:col-span-5 space-y-5">
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
            <div className="px-4 py-2.5 bg-gradient-to-r from-slate-900 to-indigo-950 text-white text-xs font-bold flex items-center justify-between">
              <span className="flex items-center gap-1.5">
                <BarChart3 className="w-3.5 h-3.5 text-indigo-300" />
                작업 통계: 담당자별 분포
              </span>
              <span className="text-[11px] bg-white/15 px-2.5 py-0.5 rounded-full">총 {summary.totalCount}건</span>
            </div>
            <div className="p-3">
              {summary.assigneeStats.length === 0 ? (
                <p className="text-xs text-slate-400 text-center py-6">집계할 이슈가 없습니다.</p>
              ) : (
                <table className="w-full text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 text-slate-500">
                      <th className="py-1.5 text-left font-semibold">담당자</th>
                      <th className="py-1.5 text-right font-semibold w-14">횟수</th>
                      <th className="py-1.5 pl-3 text-left font-semibold">퍼센트</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {summary.assigneeStats.map((stat, idx) => (
                      <tr key={stat.displayName} className="hover:bg-indigo-50/40 transition">
                        <td className="py-2 font-medium text-indigo-700 flex items-center gap-2">
                          <span
                            className="w-2.5 h-2.5 rounded-full shrink-0"
                            style={{ backgroundColor: CHART_PALETTE[idx % CHART_PALETTE.length] }}
                          />
                          <span className="truncate max-w-[130px]">{stat.displayName}</span>
                        </td>
                        <td className="py-2 text-right font-semibold text-slate-700">{stat.count}</td>
                        <td className="py-2 pl-3">
                          <div className="flex items-center gap-2">
                            <div className="flex-1 h-2.5 bg-slate-100 rounded-full overflow-hidden">
                              <div
                                className="h-full rounded-full transition-all"
                                style={{
                                  width: `${Math.max(4, stat.percentage)}%`,
                                  backgroundColor: CHART_PALETTE[idx % CHART_PALETTE.length],
                                }}
                              />
                            </div>
                            <span className="w-11 text-right text-slate-600 tabular-nums">
                              {stat.percentage}%
                            </span>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                  <tfoot>
                    <tr className="border-t border-slate-300 font-bold text-slate-800 bg-slate-50/70">
                      <td className="py-2 px-1">총계</td>
                      <td className="py-2 text-right">{summary.totalCount}</td>
                      <td className="py-2 pl-3 text-slate-500 text-[11px]">
                        진행/할일 {summary.openCount} · 완료 {summary.doneCount}
                      </td>
                    </tr>
                  </tfoot>
                </table>
              )}
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
            <div className="px-4 py-2.5 bg-gradient-to-r from-indigo-700 to-violet-700 text-white text-xs font-bold flex items-center justify-between">
              <span className="flex items-center gap-1.5">
                <PieChart className="w-3.5 h-3.5 text-indigo-200" />
                원형 차트: 담당자 및 상태 분포
              </span>
              <span className="text-[11px] bg-white/15 px-2.5 py-0.5 rounded-full">전체 {summary.totalCount}건</span>
            </div>
            <div className="p-4 flex flex-col sm:flex-row items-center justify-between gap-4">
              <div className="relative w-44 h-44 shrink-0 flex items-center justify-center">
                <svg viewBox="0 0 160 160" className="w-full h-full -rotate-90">
                  {donutSegments.length === 0 ? (
                    <circle
                      cx="80"
                      cy="80"
                      r="58"
                      fill="transparent"
                      stroke="#E2E8F0"
                      strokeWidth="26"
                    />
                  ) : (
                    donutSegments.map((seg) => (
                      <circle
                        key={seg.displayName}
                        cx="80"
                        cy="80"
                        r="58"
                        fill="transparent"
                        stroke={seg.color}
                        strokeWidth={hoveredSlice === seg.displayName ? '30' : '26'}
                        strokeDasharray={`${seg.strokeLength} ${seg.circumference}`}
                        strokeDashoffset={seg.dashOffset}
                        className="transition-all cursor-pointer"
                        onMouseEnter={() => setHoveredSlice(seg.displayName)}
                        onMouseLeave={() => setHoveredSlice(null)}
                      />
                    ))
                  )}
                </svg>
                <div className="absolute inset-0 flex flex-col items-center justify-center text-center pointer-events-none px-4">
                  <span className="text-[11px] text-slate-500 truncate max-w-[90px]">
                    {activeSlice ? activeSlice.displayName : '모든 이슈'}
                  </span>
                  <span className="text-xl font-bold text-slate-900">
                    {activeSlice ? activeSlice.count : summary.totalCount}
                  </span>
                  {activeSlice && (
                    <span className="text-[11px] font-semibold text-indigo-600">
                      {activeSlice.percentage}%
                    </span>
                  )}
                </div>
              </div>

              <div className="flex-1 w-full space-y-2 text-xs">
                <div className="font-semibold text-slate-700 border-b border-slate-200 pb-1">
                  담당자별 할당 (모든 이슈: {summary.totalCount})
                </div>
                <div className="space-y-1.5 max-h-40 overflow-y-auto">
                  {donutSegments.map((seg) => (
                    <div
                      key={seg.displayName}
                      onMouseEnter={() => setHoveredSlice(seg.displayName)}
                      onMouseLeave={() => setHoveredSlice(null)}
                      className={`flex items-center justify-between px-1.5 py-0.5 rounded cursor-pointer ${
                        hoveredSlice === seg.displayName ? 'bg-indigo-50' : ''
                      }`}
                    >
                      <span className="flex items-center gap-2 truncate text-slate-700">
                        <span
                          className="w-3 h-3 rounded-sm shrink-0"
                          style={{ backgroundColor: seg.color }}
                        />
                        {seg.displayName}
                      </span>
                      <span className="font-semibold text-slate-800 tabular-nums">{seg.count}</span>
                    </div>
                  ))}
                </div>
                <div className="pt-2 border-t border-slate-100 flex flex-wrap gap-1.5">
                  {summary.statusStats.map((st) => (
                    <span
                      key={`${st.category}-${st.statusName}`}
                      className="inline-flex items-center gap-1 px-2 py-0.5 rounded bg-slate-100 text-[11px] text-slate-700"
                    >
                      <span className="w-2 h-2 rounded-full" style={{ backgroundColor: st.color }} />
                      {st.statusName} {st.count}
                    </span>
                  ))}
                </div>
              </div>
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
            <div className="px-4 py-2.5 bg-gradient-to-r from-slate-800 to-teal-800 text-white text-xs font-bold flex items-center justify-between">
              <span>해결 시간 및 일별 완료 현황</span>
              <span className="text-[11px] bg-white/15 px-2.5 py-0.5 rounded-full">
                완료 {summary.doneCount}건
              </span>
            </div>
            <div className="p-4">
              {summary.resolutionTrend.length === 0 ? (
                <div className="py-8 text-center text-xs text-slate-400">
                  완료(DONE) 상태의 이슈가 생기면 일별 해결 시간 막대 차트가 표시됩니다.
                </div>
              ) : (
                <div className="space-y-2">
                  <div className="h-44 flex items-end gap-2 border-b border-l border-slate-200 px-3 pt-4 pb-1">
                    {summary.resolutionTrend.map((pt) => {
                      const countPct = Math.max(12, Math.round((pt.resolvedCount / maxBarMetric) * 100));
                      const daysPct = Math.max(12, Math.round((pt.avgResolutionDays / maxBarMetric) * 100));
                      const isHovered = hoveredBarDate === pt.date;
                      return (
                        <div
                          key={pt.date}
                          onMouseEnter={() => setHoveredBarDate(pt.date)}
                          onMouseLeave={() => setHoveredBarDate(null)}
                          className="flex-1 min-w-[26px] max-w-[54px] flex flex-col items-center justify-end h-full relative group"
                        >
                          {isHovered && (
                            <div className="absolute -top-2 z-10 whitespace-nowrap bg-slate-900 text-white text-[10px] px-2 py-1 rounded shadow">
                              {pt.date}: 해결 {pt.resolvedCount}건 · 평균 {pt.avgResolutionDays}일
                            </div>
                          )}
                          <div className="w-full flex items-end justify-center gap-1 h-full">
                            <div
                              className="w-3 bg-indigo-600 rounded-t transition-all"
                              style={{ height: `${countPct}%` }}
                              title={`해결 건수: ${pt.resolvedCount}건`}
                            />
                            <div
                              className="w-3 bg-teal-500 rounded-t transition-all"
                              style={{ height: `${daysPct}%` }}
                              title={`평균 소요일: ${pt.avgResolutionDays}일`}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                  <div className="flex justify-between text-[10px] text-slate-500 px-2">
                    {summary.resolutionTrend.map((pt) => (
                      <span key={pt.date} className="truncate">
                        {pt.date.slice(5)}
                      </span>
                    ))}
                  </div>
                  <div className="flex items-center justify-center gap-4 text-[11px] text-slate-600 pt-1">
                    <span className="inline-flex items-center gap-1.5">
                      <span className="w-2.5 h-2.5 rounded-sm bg-indigo-600" />
                      해결된 이슈 수
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <span className="w-2.5 h-2.5 rounded-sm bg-teal-500" />
                      평균 해결 소요일 (일)
                    </span>
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        <div className="xl:col-span-7 space-y-5">
          <PaginatedIssueTable
            title="필터 결과: 나에게 할당된 작업"
            headerColorClass="bg-gradient-to-r from-slate-900 to-indigo-900"
            items={summary.assignedToMe}
            emptyText="현재 나에게 할당된 작업이 없습니다."
            onOpenIssue={onOpenIssue}
          />

          <PaginatedIssueTable
            title="필터 결과: 내가 진행 중인 작업"
            headerColorClass="bg-gradient-to-r from-indigo-800 to-violet-800"
            items={summary.inProgressByMe}
            emptyText="현재 진행 중인 담당 작업이 없습니다."
            onOpenIssue={onOpenIssue}
          />

          <div className="space-y-1">
            <PaginatedIssueTable
              title="필터 결과: 지켜보는 작업 (Watcher)"
              headerColorClass="bg-gradient-to-r from-slate-800 to-cyan-900"
              items={summary.watchedIssues}
              showAssignee
              emptyText="지켜보고 있는 작업이 없습니다. 작업 상세에서 '지켜보기'를 눌러보세요."
              onOpenIssue={onOpenIssue}
            />
            <div className="flex items-center justify-end gap-1.5 text-[11px] text-slate-500 pr-1">
              <Eye className="w-3.5 h-3.5 text-indigo-600" />
              보고자·담당자 또는 수동 구독 중인 작업이 자동 표시됩니다.
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
