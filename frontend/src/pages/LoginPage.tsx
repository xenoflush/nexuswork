import React, { useState } from 'react';
import { Layers, LogIn, UserPlus } from 'lucide-react';
import { nexusApi } from '../api/nexusApi';
import { extractErrorMessage, tokenStorage } from '../api/client';
import type { UserProfile } from '../types/nexus';

interface LoginPageProps {
  onAuthenticated: (user: UserProfile) => void;
}

export const LoginPage: React.FC<LoginPageProps> = ({ onAuthenticated }) => {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [displayName, setDisplayName] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setErrorMsg(null);
    try {
      const auth =
        mode === 'login'
          ? await nexusApi.login(email, password)
          : await nexusApi.register(email, password, displayName);
      tokenStorage.setTokens(auth.accessToken, auth.refreshToken);
      onAuthenticated(auth.user);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const quickLogin = async (demoEmail: string) => {
    setEmail(demoEmail);
    setPassword('nexus1234!');
    setSubmitting(true);
    setErrorMsg(null);
    try {
      const auth = await nexusApi.login(demoEmail, 'nexus1234!');
      tokenStorage.setTokens(auth.accessToken, auth.refreshToken);
      onAuthenticated(auth.user);
    } catch (err) {
      setErrorMsg(extractErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-slate-950 via-indigo-950 to-slate-900 p-4">
      <div className="w-full max-w-md rounded-2xl bg-white/95 backdrop-blur shadow-2xl border border-indigo-200/40 p-8 space-y-6">
        <div className="text-center space-y-2">
          <div className="inline-flex items-center justify-center w-12 h-12 rounded-2xl bg-gradient-to-br from-indigo-600 to-violet-600 text-white shadow-lg shadow-indigo-500/30">
            <Layers className="w-6 h-6" />
          </div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">NexusWork</h1>
          <p className="text-xs text-slate-500">
            작업 트래커 · 지식 베이스 · GitHub 통합 협업 플랫폼
          </p>
        </div>

        <div className="flex rounded-lg bg-slate-100 p-1 text-xs font-medium">
          <button
            type="button"
            onClick={() => setMode('login')}
            className={`flex-1 py-1.5 rounded-md transition ${
              mode === 'login' ? 'bg-white shadow text-slate-900' : 'text-slate-500'
            }`}
          >
            로그인
          </button>
          <button
            type="button"
            onClick={() => setMode('register')}
            className={`flex-1 py-1.5 rounded-md transition ${
              mode === 'register' ? 'bg-white shadow text-slate-900' : 'text-slate-500'
            }`}
          >
            회원가입
          </button>
        </div>

        {errorMsg && (
          <div className="p-3 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">{errorMsg}</div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4 text-sm">
          {mode === 'register' && (
            <div>
              <label className="block text-xs font-medium text-slate-600 mb-1">표시 이름</label>
              <input
                type="text"
                value={displayName}
                onChange={(e) => setDisplayName(e.target.value)}
                required
                placeholder="홍길동"
                className="w-full border border-slate-200 rounded-lg px-3 py-2 outline-none focus:border-blue-500"
              />
            </div>
          )}
          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1">이메일</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              placeholder="alice@nexuswork.local"
              className="w-full border border-slate-200 rounded-lg px-3 py-2 outline-none focus:border-blue-500"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600 mb-1">비밀번호</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              minLength={8}
              placeholder="8자 이상"
              className="w-full border border-slate-200 rounded-lg px-3 py-2 outline-none focus:border-blue-500"
            />
          </div>
          <button
            type="submit"
            disabled={submitting}
            className="w-full py-2.5 rounded-xl bg-gradient-to-r from-indigo-600 to-violet-600 text-white font-semibold hover:from-indigo-700 hover:to-violet-700 shadow-md shadow-indigo-500/20 flex items-center justify-center gap-2 disabled:opacity-50 transition"
          >
            {mode === 'login' ? <LogIn className="w-4 h-4" /> : <UserPlus className="w-4 h-4" />}
            {mode === 'login' ? '로그인' : '계정 생성'}
          </button>
        </form>

        <div className="pt-4 border-t border-slate-100 space-y-2">
          <p className="text-[11px] text-slate-400 text-center">로컬 시드 계정 원클릭 테스트 (RBAC·ACL 비교용)</p>
          <div className="grid grid-cols-2 gap-2">
            <button
              type="button"
              onClick={() => void quickLogin('alice@nexuswork.local')}
              className="px-3 py-2 rounded-lg border border-slate-200 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              Alice (ADMIN)
            </button>
            <button
              type="button"
              onClick={() => void quickLogin('bob@nexuswork.local')}
              className="px-3 py-2 rounded-lg border border-slate-200 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              Bob (MEMBER)
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
