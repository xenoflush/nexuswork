import React, { useEffect, useState } from 'react';
import { FileText, Search, CheckSquare, X } from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import type { UnifiedSearchResult } from '../types/nexus';

interface CommandPaletteModalProps {
  workspaceId: number;
  open: boolean;
  onClose: () => void;
  onSelectIssue: (issueKey: string) => void;
  onSelectPage: (spaceId: number, pageId: number) => void;
}

export const CommandPaletteModal: React.FC<CommandPaletteModalProps> = ({
  workspaceId,
  open,
  onClose,
  onSelectIssue,
  onSelectPage,
}) => {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<UnifiedSearchResult[]>([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!open) {
      setQuery('');
      setResults([]);
      return;
    }
    const trimmed = query.trim();
    if (!trimmed) {
      setResults([]);
      return;
    }
    const timer = window.setTimeout(async () => {
      setLoading(true);
      try {
        const items = await nexusApi.searchUnified(workspaceId, trimmed);
        setResults(items);
      } catch {
        setResults([]);
      } finally {
        setLoading(false);
      }
    }, 200);
    return () => window.clearTimeout(timer);
  }, [open, query, workspaceId]);

  if (!open) {
    return null;
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-start justify-center bg-slate-900/50 pt-20 px-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-2xl rounded-xl bg-white shadow-2xl border border-slate-200 overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center gap-3 px-4 py-3 border-b border-slate-200">
          <Search className="w-5 h-5 text-slate-400" />
          <input
            type="text"
            autoFocus
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="이슈 키, 이슈 제목, 위키 문서 본문 통합 검색... (권한 필터 자동 적용)"
            className="flex-1 text-sm outline-none text-slate-800 placeholder:text-slate-400"
          />
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded hover:bg-slate-100 text-slate-400"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="max-h-96 overflow-y-auto divide-y divide-slate-100">
          {loading && (
            <div className="px-4 py-6 text-center text-sm text-slate-500">검색 중...</div>
          )}
          {!loading && query.trim() && results.length === 0 && (
            <div className="px-4 py-8 text-center text-sm text-slate-500">
              검색 결과가 없거나 접근 권한이 없는 항목입니다.
            </div>
          )}
          {!loading && !query.trim() && (
            <div className="px-4 py-8 text-center text-xs text-slate-400">
              예: 결제, 타임아웃, NEXUS-1, PRD 등을 입력해 이슈와 문서를 한 번에 검색하세요.
            </div>
          )}
          {!loading &&
            results.map((item) => (
              <button
                key={`${item.resultType}-${item.id}`}
                type="button"
                onClick={() => {
                  if (item.resultType === 'ISSUE') {
                    onSelectIssue(item.code);
                  } else {
                    onSelectPage(item.containerId, item.id);
                  }
                  onClose();
                }}
                className="w-full text-left px-4 py-3 hover:bg-blue-50/60 transition flex items-start gap-3"
              >
                {item.resultType === 'ISSUE' ? (
                  <CheckSquare className="w-4 h-4 mt-0.5 text-blue-600 shrink-0" />
                ) : (
                  <FileText className="w-4 h-4 mt-0.5 text-emerald-600 shrink-0" />
                )}
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-mono px-1.5 py-0.5 rounded bg-slate-100 text-slate-700">
                      {item.code}
                    </span>
                    <span className="text-sm font-medium text-slate-900 truncate">{item.title}</span>
                    <span className="ml-auto text-xs px-2 py-0.5 rounded-full bg-slate-100 text-slate-600 shrink-0">
                      {item.statusLabel}
                    </span>
                  </div>
                  {item.snippet && (
                    <p className="text-xs text-slate-500 mt-1 line-clamp-1">{item.snippet}</p>
                  )}
                </div>
              </button>
            ))}
        </div>
      </div>
    </div>
  );
};
