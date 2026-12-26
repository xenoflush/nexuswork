import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import type { ApiResponse, AuthResponse } from '../types/nexus';

const ACCESS_TOKEN_KEY = 'nexuswork_access_token';
const REFRESH_TOKEN_KEY = 'nexuswork_refresh_token';

interface RetryableConfig extends InternalAxiosRequestConfig {
  _retry?: boolean;
}

export const tokenStorage = {
  getAccessToken: (): string | null => localStorage.getItem(ACCESS_TOKEN_KEY),
  getRefreshToken: (): string | null => localStorage.getItem(REFRESH_TOKEN_KEY),
  setTokens: (accessToken: string, refreshToken: string): void => {
    localStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  },
  clear: (): void => {
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
  },
};

export const apiClient = axios.create({
  baseURL: '/api/v1',
  headers: {
    'Content-Type': 'application/json',
  },
});

let pendingRefresh: Promise<string | null> | null = null;

export const refreshAccessToken = async (): Promise<string | null> => {
  const refreshToken = tokenStorage.getRefreshToken();
  if (!refreshToken) {
    return null;
  }
  try {
    const response = await axios.post<ApiResponse<AuthResponse>>('/api/v1/auth/refresh', {
      refreshToken,
    });
    const { accessToken: nextAccess, refreshToken: nextRefresh } = response.data.data;
    tokenStorage.setTokens(nextAccess, nextRefresh);
    return nextAccess;
  } catch {
    tokenStorage.clear();
    return null;
  }
};

apiClient.interceptors.request.use((config) => {
  const token = tokenStorage.getAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const originalRequest = error.config as RetryableConfig | undefined;
    if (error.response?.status === 401 && originalRequest && !originalRequest._retry) {
      const url = originalRequest.url ?? '';
      if (!url.includes('/auth/login') && !url.includes('/auth/register') && !url.includes('/auth/refresh')) {
        originalRequest._retry = true;
        if (!pendingRefresh) {
          pendingRefresh = refreshAccessToken().finally(() => {
            pendingRefresh = null;
          });
        }
        const nextToken = await pendingRefresh;
        if (nextToken) {
          originalRequest.headers.Authorization = `Bearer ${nextToken}`;
          return apiClient(originalRequest);
        }
      }
    }
    return Promise.reject(error);
  }
);

export const extractErrorMessage = (error: unknown, fallback = '요청 처리 중 오류가 발생했습니다.'): string => {
  if (axios.isAxiosError(error)) {
    const data = error.response?.data as ApiResponse<unknown> | undefined;
    if (data?.error?.message) {
      return data.error.message;
    }
  }
  return fallback;
};
