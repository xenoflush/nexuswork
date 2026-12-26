import React, { useEffect, useState } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { nexusApi } from './api/nexusApi';
import { tokenStorage } from './api/client';
import { LoginPage } from './pages/LoginPage';
import { WorkspaceShell } from './pages/WorkspaceShell';
import type { UserProfile } from './types/nexus';

interface ErrorBoundaryState {
  hasError: boolean;
  errorMessage: string;
}

class AppErrorBoundary extends React.Component<
  { children: React.ReactNode },
  ErrorBoundaryState
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false, errorMessage: '' };
  }

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { hasError: true, errorMessage: error.message || '알 수 없는 화면 오류' };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen flex items-center justify-center bg-slate-50 p-6">
          <div className="max-w-md w-full bg-white rounded-xl border border-red-200 shadow-lg p-6 space-y-3 text-xs">
            <h2 className="text-sm font-bold text-red-700">화면 렌더링 중 오류가 발생했습니다</h2>
            <p className="text-slate-600 break-all">{this.state.errorMessage}</p>
            <button
              type="button"
              onClick={() => {
                tokenStorage.clear();
                window.location.reload();
              }}
              className="px-3 py-1.5 rounded bg-blue-600 text-white font-semibold hover:bg-blue-700"
            >
              세션 초기화 후 새로고침
            </button>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

export const App: React.FC = () => {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [initializing, setInitializing] = useState(true);

  useEffect(() => {
    const token = tokenStorage.getAccessToken();
    if (!token) {
      setInitializing(false);
      return;
    }
    nexusApi
      .getMe()
      .then((profile) => setUser(profile))
      .catch(() => {
        tokenStorage.clear();
        setUser(null);
      })
      .finally(() => setInitializing(false));
  }, []);

  if (initializing) {
    return (
      <div className="min-h-screen flex items-center justify-center text-sm text-slate-500">
        NexusWork 로딩 중...
      </div>
    );
  }

  return (
    <AppErrorBoundary>
      <QueryClientProvider client={queryClient}>
        {user ? (
          <WorkspaceShell
            user={user}
            onLogout={() => {
              void nexusApi.logout().catch(() => undefined).finally(() => {
                tokenStorage.clear();
                queryClient.clear();
                setUser(null);
              });
            }}
          />
        ) : (
          <LoginPage onAuthenticated={setUser} />
        )}
      </QueryClientProvider>
    </AppErrorBoundary>
  );
};

export default App;
