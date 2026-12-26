import React, { useState } from 'react';
import { Check, Copy, GitBranch, KeyRound, PlayCircle, Plus, ShieldCheck } from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import { extractErrorMessage } from '../api/client';
import type {
  GithubIntegration,
  GithubRepoBinding,
  IssueSummary,
  Project,
  WebhookProcessResult,
} from '../types/nexus';

interface GithubIntegrationPanelProps {
  workspaceId: number;
  integrations: GithubIntegration[];
  bindings: GithubRepoBinding[];
  projects: Project[];
  issues: IssueSummary[];
  onRefresh: () => void;
  onOpenIssue: (issueKey: string) => void;
}

export const GithubIntegrationPanel: React.FC<GithubIntegrationPanelProps> = ({
  workspaceId,
  integrations,
  bindings,
  projects,
  issues,
  onRefresh,
  onOpenIssue,
}) => {
  const [name, setName] = useState('');
  const [owner, setOwner] = useState('');
  const [accessToken, setAccessToken] = useState('');
  const [webhookSecret, setWebhookSecret] = useState('');

  const [bindIntegrationId, setBindIntegrationId] = useState<string>(
    integrations[0] ? String(integrations[0].id) : ''
  );
  const [bindProjectId, setBindProjectId] = useState<string>(
    projects[0] ? String(projects[0].id) : ''
  );
  const [repoFullName, setRepoFullName] = useState('');
  const [autoTransition, setAutoTransition] = useState(true);

  const [simBindingId, setSimBindingId] = useState<string>(
    bindings[0] ? String(bindings[0].id) : ''
  );
  const [simScenario, setSimScenario] = useState('PR_REVIEW');
  const [simIssueKey, setSimIssueKey] = useState(issues[0]?.issueKey ?? 'NEXUS-1');
  const [simCommentBody, setSimCommentBody] = useState('');
  const [simResult, setSimResult] = useState<WebhookProcessResult | null>(null);

  const [copiedId, setCopiedId] = useState<number | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const handleCreateIntegration = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      setErrorMsg(null);
      await nexusApi.createGithubIntegration(workspaceId, {
        name: name.trim(),
        githubOwner: owner.trim(),
        accessToken: accessToken.trim(),
        webhookSecret: webhookSecret.trim(),
      });
      setName('');
      setOwner('');
      setAccessToken('');
      setWebhookSecret('');
      onRefresh();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleBindRepo = async (e: React.FormEvent) => {
    e.preventDefault();
    const intId = Number(bindIntegrationId || integrations[0]?.id);
    const projId = Number(bindProjectId || projects[0]?.id);
    if (!intId || !projId) {
      return;
    }
    try {
      setErrorMsg(null);
      await nexusApi.bindGithubRepo(workspaceId, {
        integrationId: intId,
        projectId: projId,
        repoFullName: repoFullName.trim(),
        defaultBranch: 'main',
        autoTransition,
      });
      setRepoFullName('');
      onRefresh();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  const handleSimulate = async (e: React.FormEvent) => {
    e.preventDefault();
    const bId = Number(simBindingId || bindings[0]?.id);
    if (!bId) {
      return;
    }
    try {
      setErrorMsg(null);
      const res = await nexusApi.simulateGithubWebhook(workspaceId, bId, {
        scenario: simScenario,
        issueKey: simIssueKey.trim().toUpperCase(),
        commentBody: simScenario === 'PR_COMMENT' && simCommentBody.trim() ? simCommentBody.trim() : undefined,
      });
      setSimResult(res);
      onRefresh();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      {errorMsg && (
        <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">{errorMsg}</div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-4">
          <div className="flex items-center gap-2">
            <KeyRound className="w-4 h-4 text-slate-700" />
            <h2 className="text-sm font-bold text-slate-900">1. GitHub 자격 증명 등록 (AES-256-GCM 암호화)</h2>
          </div>

          <div className="space-y-2">
            {integrations.map((item) => (
              <div
                key={item.id}
                className="p-3 rounded-lg bg-slate-50 border border-slate-200 flex items-center justify-between text-xs"
              >
                <div>
                  <div className="font-semibold text-slate-800">{item.name} ({item.githubOwner})</div>
                  <div className="text-slate-500 font-mono mt-0.5">
                    PAT: {item.tokenMasked} · Secret: {item.secretMasked}
                  </div>
                </div>
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded bg-emerald-100 text-emerald-800 text-[11px]">
                  <ShieldCheck className="w-3 h-3" />
                  암호화됨
                </span>
              </div>
            ))}
          </div>

          <form onSubmit={handleCreateIntegration} className="space-y-2 text-xs pt-2 border-t border-slate-100">
            <div className="grid grid-cols-2 gap-2">
              <input
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="연동 이름 (예: Team GitHub)"
                required
                className="border border-slate-200 rounded-lg px-2.5 py-1.5"
              />
              <input
                type="text"
                value={owner}
                onChange={(e) => setOwner(e.target.value)}
                placeholder="GitHub Owner/Org"
                required
                className="border border-slate-200 rounded-lg px-2.5 py-1.5"
              />
            </div>
            <input
              type="password"
              value={accessToken}
              onChange={(e) => setAccessToken(e.target.value)}
              placeholder="GitHub Personal Access Token (ghp_...)"
              required
              className="w-full border border-slate-200 rounded-lg px-2.5 py-1.5"
            />
            <input
              type="password"
              value={webhookSecret}
              onChange={(e) => setWebhookSecret(e.target.value)}
              placeholder="Webhook Secret (8자 이상)"
              required
              minLength={8}
              className="w-full border border-slate-200 rounded-lg px-2.5 py-1.5"
            />
            <button
              type="submit"
              className="px-3 py-1.5 rounded-lg bg-slate-900 text-white font-medium hover:bg-slate-800 flex items-center gap-1"
            >
              <Plus className="w-3.5 h-3.5" />
              연동 등록
            </button>
          </form>
        </div>

        <div className="bg-white rounded-xl border border-slate-200 p-5 space-y-4">
          <div className="flex items-center gap-2">
            <GitBranch className="w-4 h-4 text-blue-600" />
            <h2 className="text-sm font-bold text-slate-900">2. 프로젝트 - 저장소 바인딩 및 Webhook URL</h2>
          </div>

          <div className="space-y-2">
            {bindings.map((b) => (
              <div key={b.id} className="p-3 rounded-lg bg-slate-50 border border-slate-200 text-xs space-y-1.5">
                <div className="flex items-center justify-between">
                  <div className="font-semibold text-slate-800">
                    [{b.projectKey}] ↔ {b.repoFullName}
                  </div>
                  <span className="px-2 py-0.5 rounded bg-blue-100 text-blue-800 text-[11px]">
                    {b.autoTransition ? '자동 전이 ON' : '링크만'}
                  </span>
                </div>
                <div className="flex items-center justify-between bg-white px-2.5 py-1.5 rounded border border-slate-200 font-mono text-[11px] text-slate-600">
                  <span className="truncate">{window.location.origin}{b.webhookEndpointPath}</span>
                  <button
                    type="button"
                    onClick={() => {
                      void navigator.clipboard.writeText(window.location.origin + b.webhookEndpointPath);
                      setCopiedId(b.id);
                      window.setTimeout(() => setCopiedId(null), 1500);
                    }}
                    className="ml-2 text-blue-600 hover:underline flex items-center gap-1 shrink-0"
                  >
                    {copiedId === b.id ? <Check className="w-3 h-3" /> : <Copy className="w-3 h-3" />}
                    복사
                  </button>
                </div>
              </div>
            ))}
          </div>

          <form onSubmit={handleBindRepo} className="space-y-2 text-xs pt-2 border-t border-slate-100">
            <div className="grid grid-cols-2 gap-2">
              <select
                value={bindIntegrationId || (integrations[0]?.id ?? '')}
                onChange={(e) => setBindIntegrationId(e.target.value)}
                className="border border-slate-200 rounded-lg px-2 py-1.5"
              >
                {integrations.map((i) => (
                  <option key={i.id} value={i.id}>
                    {i.name}
                  </option>
                ))}
              </select>
              <select
                value={bindProjectId || (projects[0]?.id ?? '')}
                onChange={(e) => setBindProjectId(e.target.value)}
                className="border border-slate-200 rounded-lg px-2 py-1.5"
              >
                {projects.map((p) => (
                  <option key={p.id} value={p.id}>
                    [{p.projectKey}] {p.name}
                  </option>
                ))}
              </select>
            </div>
            <input
              type="text"
              value={repoFullName}
              onChange={(e) => setRepoFullName(e.target.value)}
              placeholder="owner/repo (예: nexus-eng/payment-api)"
              required
              className="w-full border border-slate-200 rounded-lg px-2.5 py-1.5"
            />
            <label className="flex items-center gap-2 text-slate-600">
              <input
                type="checkbox"
                checked={autoTransition}
                onChange={(e) => setAutoTransition(e.target.checked)}
              />
              PR Open/Review/Merge 시 이슈 상태 자동 전이 (완료 이슈 역행 방지)
            </label>
            <button
              type="submit"
              className="px-3 py-1.5 rounded-lg bg-blue-600 text-white font-medium hover:bg-blue-700"
            >
              저장소 바인딩 추가
            </button>
          </form>
        </div>
      </div>

      <div className="bg-white rounded-xl border border-indigo-200 p-5 space-y-4">
        <div className="flex items-center gap-2">
          <PlayCircle className="w-5 h-5 text-indigo-600" />
          <div>
            <h2 className="text-sm font-bold text-slate-900">
              3. 로컬 IntelliJ Webhook 시뮬레이터 (실제 HMAC-SHA256 서명 · 멱등성 · 상태 자동 전이 검증)
            </h2>
            <p className="text-xs text-slate-500">
              외부 터널링(ngrok) 없이도 실제 GitHub 서명 검증과 동일한 파이프라인으로 PR/커밋/상태 전이를 즉시 테스트합니다.
            </p>
          </div>
        </div>

        <form onSubmit={handleSimulate} className="flex flex-wrap items-center gap-2 text-xs">
          <select
            value={simBindingId || (bindings[0]?.id ?? '')}
            onChange={(e) => setSimBindingId(e.target.value)}
            className="border border-slate-200 rounded-lg px-2.5 py-2"
          >
            {bindings.map((b) => (
              <option key={b.id} value={b.id}>
                [{b.projectKey}] {b.repoFullName}
              </option>
            ))}
          </select>
          <select
            value={simScenario}
            onChange={(e) => setSimScenario(e.target.value)}
            className="border border-slate-200 rounded-lg px-2.5 py-2"
          >
            <option value="CREATE_BRANCH">브랜치 생성 (→ 진행 중)</option>
            <option value="PUSH_COMMIT">스마트 커밋 Push</option>
            <option value="PR_OPEN">PR Open (→ 진행 중)</option>
            <option value="PR_REVIEW">PR 리뷰 요청 (→ 리뷰 중)</option>
            <option value="PR_MERGE">PR Merge (→ 완료)</option>
            <option value="PR_COMMENT">PR 코멘트 수신 (GitHub → 작업 트래커 동기화)</option>
          </select>
          <input
            type="text"
            value={simIssueKey}
            onChange={(e) => setSimIssueKey(e.target.value)}
            placeholder="이슈 키 (예: NEXUS-1)"
            className="w-36 border border-slate-200 rounded-lg px-2.5 py-2 uppercase font-mono"
          />
          {simScenario === 'PR_COMMENT' && (
            <input
              type="text"
              value={simCommentBody}
              onChange={(e) => setSimCommentBody(e.target.value)}
              placeholder="동기화할 PR 코멘트 내용 (먼저 PR Open 실행 필요)"
              className="w-72 border border-slate-200 rounded-lg px-2.5 py-2"
            />
          )}
          <button
            type="submit"
            className="px-4 py-2 rounded-lg bg-indigo-600 text-white font-semibold hover:bg-indigo-700"
          >
            Webhook 이벤트 발송
          </button>
          <button
            type="button"
            onClick={() => simIssueKey && onOpenIssue(simIssueKey.trim().toUpperCase())}
            className="px-3 py-2 rounded-lg border border-slate-200 text-slate-700 hover:bg-slate-50"
          >
            대상 이슈 열기
          </button>
        </form>

        {simResult && (
          <div className="p-3 rounded-lg bg-indigo-50 border border-indigo-200 text-xs text-indigo-900">
            결과: {simResult.summary} · 매칭된 이슈 {simResult.linkedIssueCount}건 (중복 여부:{' '}
            {simResult.duplicate ? '중복 무시' : '신규 처리'})
          </div>
        )}
      </div>
    </div>
  );
};
