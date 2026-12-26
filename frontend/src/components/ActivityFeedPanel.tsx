import React from 'react';
import { Activity, CheckSquare, FileText } from 'lucide-react';
import type { ActivityLog } from '../types/nexus';

interface ActivityFeedPanelProps {
  activities: ActivityLog[];
  onOpenPageById: (pageId: number) => void;
}

export const ActivityFeedPanel: React.FC<ActivityFeedPanelProps> = ({
  activities,
  onOpenPageById,
}) => {
  return (
    <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-4">
      <div className="flex items-center gap-2">
        <Activity className="w-5 h-5 text-blue-600" />
        <h2 className="text-base font-bold text-slate-900">워크스페이스 실시간 활동 로그</h2>
      </div>
      <div className="divide-y divide-slate-100">
        {activities.length === 0 ? (
          <p className="text-sm text-slate-400 py-8 text-center">기록된 활동 이력이 없습니다.</p>
        ) : (
          activities.map((item) => (
            <div key={item.id} className="py-3 flex items-center justify-between gap-4 text-xs">
              <div className="flex items-center gap-3 min-w-0">
                {item.entityType === 'ISSUE' ? (
                  <CheckSquare className="w-4 h-4 text-blue-600 shrink-0" />
                ) : (
                  <FileText className="w-4 h-4 text-emerald-600 shrink-0" />
                )}
                <div className="min-w-0">
                  <div className="text-slate-800">
                    <span className="font-semibold">{item.actorName}</span> · {item.detail}
                  </div>
                  <div className="text-slate-500 truncate">
                    {item.entityType === 'PAGE' ? (
                      <button
                        type="button"
                        onClick={() => onOpenPageById(item.entityId)}
                        className="hover:underline text-emerald-700 font-medium"
                      >
                        {item.entityLabel}
                      </button>
                    ) : (
                      <span className="font-medium text-slate-700">{item.entityLabel}</span>
                    )}
                  </div>
                </div>
              </div>
              <div className="text-right shrink-0">
                <span className="inline-block px-2 py-0.5 rounded bg-slate-100 text-slate-600 font-mono text-[10px]">
                  {item.actionType}
                </span>
                <div className="text-[11px] text-slate-400 mt-1">
                  {new Date(item.createdAt).toLocaleString('ko-KR')}
                </div>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
};
