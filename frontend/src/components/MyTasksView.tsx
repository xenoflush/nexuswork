import React from 'react';
import { AlertCircle, Calendar, CheckSquare, ShieldAlert } from 'lucide-react';
import type { MyTaskItem, Project } from '../types/nexus';
import { nexusApi } from '../api/nexusApi';

interface MyTasksViewProps {
  workspaceId: number;
  tasks: MyTaskItem[];
  projects: Project[];
  onOpenIssue: (issueKey: string) => void;
  onRefresh: () => void;
}

export const MyTasksView: React.FC<MyTasksViewProps> = ({
  workspaceId,
  tasks,
  projects,
  onOpenIssue,
  onRefresh,
}) => {
  const overdueTasks = tasks.filter((t) => t.overdue);
  const upcomingTasks = tasks.filter((t) => !t.overdue);

  const renderRow = (task: MyTaskItem) => {
    const statuses = projects.find((p) => p.id === task.projectId)?.statuses ?? [];
    return (
      <div
        key={task.id}
        className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 hover:bg-slate-50 transition"
      >
        <div className="min-w-0 flex-1 space-y-1">
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => onOpenIssue(task.issueKey)}
              className="text-xs font-mono font-semibold text-blue-700 hover:underline"
            >
              {task.issueKey}
            </button>
            <button
              type="button"
              onClick={() => onOpenIssue(task.issueKey)}
              className="text-sm font-medium text-slate-900 hover:text-blue-700 truncate text-left"
            >
              {task.title}
            </button>
            {task.openBlockerCount > 0 && (
              <span className="inline-flex items-center gap-1 text-[11px] px-2 py-0.5 rounded-full bg-amber-100 text-amber-800 font-medium">
                <ShieldAlert className="w-3 h-3" />
                선행 블로킹 {task.openBlockerCount}건
              </span>
            )}
            {task.labels.map((lbl) => (
              <span
                key={lbl.id}
                className="text-[10px] font-semibold px-2 py-0.5 rounded-full text-white"
                style={{ backgroundColor: lbl.color }}
              >
                {lbl.name}
              </span>
            ))}
          </div>
          <div className="flex items-center gap-3 text-xs text-slate-500">
            <span>{task.priority}</span>
            {task.dueDate && (
              <span className={`inline-flex items-center gap-1 ${task.overdue ? 'text-red-600 font-semibold' : ''}`}>
                <Calendar className="w-3 h-3" />
                마감 {task.dueDate}
              </span>
            )}
            {task.checklistTotal > 0 && (
              <span className="inline-flex items-center gap-1">
                <CheckSquare className="w-3 h-3" />
                체크리스트 {task.checklistDone}/{task.checklistTotal}
              </span>
            )}
          </div>
        </div>

        <select
          value={task.statusId}
          onChange={async (e) => {
            await nexusApi.moveIssue(workspaceId, task.projectId, task.id, {
              targetStatusId: Number(e.target.value),
            });
            onRefresh();
          }}
          className="text-xs border border-slate-200 rounded-lg px-2.5 py-1.5 bg-white font-medium"
        >
          {statuses.map((st) => (
            <option key={st.id} value={st.id}>
              {st.name}
            </option>
          ))}
        </select>
      </div>
    );
  };

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-xl border border-slate-200 p-4 flex items-center justify-between">
        <div>
          <h2 className="text-base font-bold text-slate-900">내 작업 (My Tasks)</h2>
          <p className="text-xs text-slate-500">나에게 할당된 미완료 작업을 마감 지연 및 우선순위 기준으로 모아 봅니다.</p>
        </div>
        <span className="text-xs font-semibold px-3 py-1 rounded-full bg-blue-50 text-blue-700">
          미완료 총 {tasks.length}건
        </span>
      </div>

      {overdueTasks.length > 0 && (
        <div className="bg-white rounded-xl border border-red-200 overflow-hidden">
          <div className="px-4 py-2.5 bg-red-50 border-b border-red-200 flex items-center gap-2 text-xs font-bold text-red-700">
            <AlertCircle className="w-4 h-4" />
            마감 기한 경과 ({overdueTasks.length}건)
          </div>
          <div className="divide-y divide-slate-100">{overdueTasks.map(renderRow)}</div>
        </div>
      )}

      <div className="bg-white rounded-xl border border-slate-200 overflow-hidden">
        <div className="px-4 py-2.5 bg-slate-50 border-b border-slate-200 text-xs font-bold text-slate-700">
          진행 예정 및 활성 작업 ({upcomingTasks.length}건)
        </div>
        {upcomingTasks.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-400">남아 있는 예정 작업이 없습니다.</div>
        ) : (
          <div className="divide-y divide-slate-100">{upcomingTasks.map(renderRow)}</div>
        )}
      </div>
    </div>
  );
};
