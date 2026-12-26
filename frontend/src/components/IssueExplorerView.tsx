import React, { useMemo, useState } from 'react';
import { Bug, CheckSquare, Eye, Layers, Search, ShieldAlert, Zap } from 'lucide-react';
import type {
  DashboardIssueItem,
  IssuePriority,
  IssueType,
  Project,
  StatusCategory,
  WorkspaceMember,
} from '../types/nexus';

interface IssueExplorerViewProps {
  issues: DashboardIssueItem[];
  projects: Project[];
  members: WorkspaceMember[];
  currentUserId: number;
  initialPreset?: 'ALL' | 'ASSIGNED' | 'WATCHING';
  onOpenIssue: (issueKey: string) => void;
}

const PRIORITY_STYLE: Record<IssuePriority, string> = {
  HIGHEST: 'bg-red-100 text-red-700',
  HIGH: 'bg-orange-100 text-orange-700',
  MEDIUM: 'bg-amber-100 text-amber-700',
  LOW: 'bg-sky-100 text-sky-700',
  LOWEST: 'bg-slate-100 text-slate-600',
};

const renderTypeIcon = (type: IssueType) => {
  switch (type) {
    case 'EPIC':
      return <Zap className="w-3.5 h-3.5 text-purple-600" />;
    case 'STORY':
      return <Layers className="w-3.5 h-3.5 text-emerald-600" />;
    case 'BUG':
      return <Bug className="w-3.5 h-3.5 text-red-600" />;
    case 'SUBTASK':
      return <CheckSquare className="w-3.5 h-3.5 text-sky-500" />;
    default:
      return <CheckSquare className="w-3.5 h-3.5 text-blue-600" />;
  }
};

export const IssueExplorerView: React.FC<IssueExplorerViewProps> = ({
  issues,
  projects,
  members,
  currentUserId,
  initialPreset = 'ALL',
  onOpenIssue,
}) => {
  const [preset, setPreset] = useState<'ALL' | 'ASSIGNED' | 'REPORTED' | 'WATCHING' | 'OVERDUE'>(
    initialPreset
  );
  const [keyword, setKeyword] = useState('');
  const [projectFilter, setProjectFilter] = useState<string>('');
  const [assigneeFilter, setAssigneeFilter] = useState<string>('');
  const [categoryFilter, setCategoryFilter] = useState<StatusCategory | ''>('');
  const [page, setPage] = useState(1);

  const today = new Date().toISOString().slice(0, 10);

  const filteredIssues = useMemo(() => {
    const q = keyword.trim().toLowerCase();
    return issues.filter((item) => {
      if (preset === 'ASSIGNED' && item.assigneeId !== currentUserId) {
        return false;
      }
      if (preset === 'REPORTED' && item.reporterId !== currentUserId) {
        return false;
      }
      if (preset === 'WATCHING' && !item.watching) {
        return false;
      }
      if (
        preset === 'OVERDUE' &&
        (!item.dueDate || item.dueDate >= today || item.statusCategory === 'DONE')
      ) {
        return false;
      }
      if (projectFilter && String(item.projectId) !== projectFilter) {
        return false;
      }
      if (assigneeFilter === 'UNASSIGNED' && item.assigneeId !== null) {
        return false;
      }
      if (assigneeFilter && assigneeFilter !== 'UNASSIGNED' && String(item.assigneeId) !== assigneeFilter) {
        return false;
      }
      if (categoryFilter && item.statusCategory !== categoryFilter) {
        return false;
      }
      if (
        q &&
        !item.issueKey.toLowerCase().includes(q) &&
        !item.title.toLowerCase().includes(q) &&
        !(item.assigneeName ?? '').toLowerCase().includes(q) &&
        !item.reporterName.toLowerCase().includes(q)
      ) {
        return false;
      }
      return true;
    });
  }, [issues, preset, keyword, projectFilter, assigneeFilter, categoryFilter, currentUserId, today]);

  const pageSize = 15;
  const totalPages = Math.max(1, Math.ceil(filteredIssues.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const rows = filteredIssues.slice((safePage - 1) * pageSize, safePage * pageSize);

  return (
    <div className="space-y-4">
      <div className="bg-white rounded-lg border border-slate-200 p-4 space-y-3 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h1 className="text-base font-bold text-slate-900">이슈 탐색기 (Issue Navigator)</h1>
            <p className="text-xs text-slate-500">
              담당자, 보고자, 지켜보는 이슈, 상태 및 키워드로 전체 이슈를 필터링합니다.
            </p>
          </div>
          <div className="flex flex-wrap gap-1.5 text-xs">
            {(
              [
                ['ALL', '전체 이슈'],
                ['ASSIGNED', '나에게 할당됨'],
                ['REPORTED', '내가 보고함'],
                ['WATCHING', '지켜보는 이슈'],
                ['OVERDUE', '마감 지연'],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => {
                  setPreset(key);
                  setPage(1);
                }}
                className={`px-3 py-1 rounded-full font-medium transition ${
                  preset === key
                    ? 'bg-indigo-600 text-white shadow-sm'
                    : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-2 text-xs">
          <div className="relative">
            <Search className="w-3.5 h-3.5 text-slate-400 absolute left-2.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={keyword}
              onChange={(e) => {
                setKeyword(e.target.value);
                setPage(1);
              }}
              placeholder="키, 제목, 담당자, 보고자 검색..."
              className="w-full pl-8 pr-3 py-1.5 border border-slate-200 rounded-md outline-none focus:border-blue-500"
            />
          </div>
          <select
            value={projectFilter}
            onChange={(e) => {
              setProjectFilter(e.target.value);
              setPage(1);
            }}
            className="border border-slate-200 rounded-md px-2.5 py-1.5 bg-white"
          >
            <option value="">모든 프로젝트</option>
            {projects.map((p) => (
              <option key={p.id} value={p.id}>
                [{p.projectKey}] {p.name}
              </option>
            ))}
          </select>
          <select
            value={assigneeFilter}
            onChange={(e) => {
              setAssigneeFilter(e.target.value);
              setPage(1);
            }}
            className="border border-slate-200 rounded-md px-2.5 py-1.5 bg-white"
          >
            <option value="">모든 담당자</option>
            <option value="UNASSIGNED">미배정</option>
            {members.map((m) => (
              <option key={m.userId} value={m.userId}>
                {m.displayName}
              </option>
            ))}
          </select>
          <select
            value={categoryFilter}
            onChange={(e) => {
              setCategoryFilter(e.target.value as StatusCategory | '');
              setPage(1);
            }}
            className="border border-slate-200 rounded-md px-2.5 py-1.5 bg-white"
          >
            <option value="">모든 상태</option>
            <option value="TODO">할 일 (TODO)</option>
            <option value="IN_PROGRESS">진행 중 (IN_PROGRESS)</option>
            <option value="DONE">완료 (DONE)</option>
          </select>
        </div>
      </div>

      <div className="bg-white rounded-lg border border-slate-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left border-collapse">
            <thead>
              <tr className="bg-slate-50 border-b border-slate-200 text-slate-600">
                <th className="py-2.5 px-3 w-10">유형</th>
                <th className="py-2.5 px-2 w-24">키</th>
                <th className="py-2.5 px-2">요약</th>
                <th className="py-2.5 px-2 w-20">우선순위</th>
                <th className="py-2.5 px-2 w-24">상태</th>
                <th className="py-2.5 px-2 w-28">진행률</th>
                <th className="py-2.5 px-2 w-28">담당자</th>
                <th className="py-2.5 px-2 w-28">보고자</th>
                <th className="py-2.5 px-2 w-24">일정</th>
                <th className="py-2.5 px-3 w-20 text-right">생성일</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {rows.length === 0 ? (
                <tr>
                  <td colSpan={10} className="py-10 text-center text-slate-400">
                    조건에 일치하는 이슈가 없습니다.
                  </td>
                </tr>
              ) : (
                rows.map((item) => {
                  const isOverdue = Boolean(
                    item.dueDate && item.dueDate < today && item.statusCategory !== 'DONE'
                  );
                  return (
                    <tr
                      key={item.id}
                      onClick={() => onOpenIssue(item.issueKey)}
                      className="hover:bg-blue-50/50 cursor-pointer transition"
                    >
                      <td className="py-2.5 px-3">{renderTypeIcon(item.issueType)}</td>
                      <td className="py-2.5 px-2 font-mono font-semibold text-blue-700 whitespace-nowrap">
                        {item.issueKey}
                      </td>
                      <td className="py-2.5 px-2 font-medium text-slate-800 max-w-[320px]">
                        <div className="flex items-center gap-1.5">
                          <span className="truncate">{item.title}</span>
                          {item.watching && (
                            <span title="지켜보는 중" className="inline-flex shrink-0">
                              <Eye className="w-3 h-3 text-cyan-700" />
                            </span>
                          )}
                          {item.openBlockerCount > 0 && (
                            <span className="inline-flex items-center gap-0.5 text-[10px] px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 shrink-0">
                              <ShieldAlert className="w-3 h-3" />
                              {item.openBlockerCount}
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="py-2.5 px-2">
                        <span className={`px-1.5 py-0.5 rounded text-[10px] font-semibold ${PRIORITY_STYLE[item.priority]}`}>
                          {item.priority}
                        </span>
                      </td>
                      <td className="py-2.5 px-2">
                        <span
                          className="inline-block px-2 py-0.5 rounded text-[10px] font-semibold text-white whitespace-nowrap"
                          style={{ backgroundColor: item.statusColor }}
                        >
                          {item.statusName}
                        </span>
                      </td>
                      <td className="py-2.5 px-2">
                        <div className="flex items-center gap-1.5">
                          <div className="w-16 h-2 bg-slate-100 rounded-full overflow-hidden">
                            <div
                              className="h-full bg-emerald-500 rounded-full"
                              style={{ width: `${item.progressPercent}%` }}
                            />
                          </div>
                          <span className="text-[11px] text-slate-600 tabular-nums">
                            {item.progressPercent}%
                          </span>
                        </div>
                      </td>
                      <td className="py-2.5 px-2 text-slate-700 truncate max-w-[110px]">
                        {item.assigneeName ?? '미배정'}
                      </td>
                      <td className="py-2.5 px-2 text-slate-600 truncate max-w-[110px]">
                        {item.reporterName}
                      </td>
                      <td className={`py-2.5 px-2 whitespace-nowrap ${isOverdue ? 'text-red-600 font-semibold' : 'text-slate-500'}`}>
                        {item.dueDate ?? '-'}
                      </td>
                      <td className="py-2.5 px-3 text-slate-400 text-right whitespace-nowrap">
                        {item.createdAt.slice(0, 10)}
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
        <div className="px-4 py-2.5 bg-slate-50 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
          <span>총 {filteredIssues.length}건</span>
          {totalPages > 1 && (
            <div className="flex items-center gap-1">
              {Array.from({ length: totalPages }, (_, idx) => idx + 1).map((pageNo) => (
                <button
                  key={pageNo}
                  type="button"
                  onClick={() => setPage(pageNo)}
                  className={`px-2.5 py-0.5 rounded ${
                    pageNo === safePage
                      ? 'bg-blue-600 text-white font-semibold'
                      : 'hover:bg-slate-200 text-slate-600'
                  }`}
                >
                  {pageNo}
                </button>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
