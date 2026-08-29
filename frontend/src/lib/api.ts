import { apiFetch, getApiBaseUrl } from "./config";

export interface AutomationStatusResponse {
    status: 'idle' | 'login_needed' | 'otp_needed' | 'logged_in' | 'exporting' | 'ready_to_download' | 'downloading' | 'completed' | 'error';
    message?: string;
}

export interface ChatMessage {
    role: 'user' | 'assistant';
    content: string;
    thoughts?: unknown[];
}

async function readJson(res: Response) {
    return res.json();
}

export const api = {
    getSettings: async () => {
        const res = await apiFetch(`/api/settings`);
        if (!res.ok) throw new Error('Failed to fetch settings');
        return readJson(res);
    },

    saveSettings: async (settings: { daily_sync_time: string; email?: string }) => {
        const res = await apiFetch(`/api/settings`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(settings)
        });
        if (!res.ok) throw new Error('Failed to save settings');
        return readJson(res);
    },

    clearSession: async () => {
        const res = await apiFetch(`/api/automation/clear-session`, { method: 'POST' });
        if (!res.ok) throw new Error('Failed to clear session');
        return readJson(res);
    },

    startLogin: async (email: string) => {
        const res = await apiFetch(`/api/automation/start-login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email })
        });
        const data = await readJson(res);
        if (!res.ok) throw new Error(data.detail || 'Login failed');
        return data;
    },

    submitOtp: async (otp: string) => {
        const res = await apiFetch(`/api/automation/submit-otp`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ otp })
        });
        const data = await readJson(res);
        if (!res.ok) throw new Error(data.detail || 'OTP failed');
        return data;
    },

    requestExport: async () => {
        const res = await apiFetch(`/api/automation/request-export`, { method: 'POST' });
        const data = await readJson(res);
        if (!res.ok) throw new Error(data.detail || 'Export request failed');
        return data;
    },

    checkStatus: async (): Promise<AutomationStatusResponse> => {
        const res = await apiFetch(`/api/automation/check-status`, { method: 'POST' });
        if (!res.ok) throw new Error('Failed to check status');
        return readJson(res);
    },

    downloadExport: async () => {
        const res = await apiFetch(`/api/automation/download`, { method: 'POST' });
        const data = await readJson(res);
        if (!res.ok) throw new Error(data.detail || 'Download failed');
        return data;
    },

    uploadZip: async (file: File) => {
        const formData = new FormData();
        formData.append('file', file);
        let res: Response;
        try {
            res = await apiFetch(`/api/ingest/zip`, {
                method: 'POST',
                body: formData,
            });
        } catch (err) {
            const msg = err instanceof Error ? err.message : String(err);
            throw new Error(
                msg.includes("Failed to fetch")
                    ? "Could not reach the Aura-Cracker API. Ensure the server is running and reachable."
                    : msg,
            );
        }
        let data: { detail?: string; message?: string };
        try {
            data = await readJson(res);
        } catch {
            throw new Error(
                res.ok ? "Invalid server response" : `Upload failed (HTTP ${res.status})`,
            );
        }
        if (!res.ok) {
            throw new Error(
                typeof data.detail === "string"
                    ? data.detail
                    : data.message || `Upload failed (HTTP ${res.status})`,
            );
        }
        return data;
    },

    getDailyData: async (date: string) => {
        const res = await apiFetch(`/api/days/${date}`);
        if (!res.ok) throw new Error('Failed to fetch daily data');
        return readJson(res);
    },

    getQuery: async (path: string, startDate?: string, endDate?: string) => {
        const params = new URLSearchParams({ path });
        if (startDate) params.append('start_date', startDate);
        if (endDate) params.append('end_date', endDate);

        const res = await apiFetch(`/api/query?${params.toString()}`);
        if (!res.ok) throw new Error('Failed to fetch query data');
        return readJson(res);
    },

    getSchema: async () => {
        const res = await apiFetch(`/api/schema`);
        if (!res.ok) throw new Error('Failed to fetch schema');
        return readJson(res);
    },

    getTrends: async (metric: string, startDate: string, endDate: string) => {
        return api.getQuery(metric, startDate, endDate);
    },

    getLayout: async () => {
        const res = await apiFetch(`/api/dashboard`);
        if (!res.ok) throw new Error('Failed to fetch layout');
        return readJson(res);
    },

    saveLayout: async (layout: unknown) => {
        const res = await apiFetch(`/api/dashboard`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(layout)
        });
        if (!res.ok) throw new Error('Failed to save layout');
        return readJson(res);
    },

    sendChatMessage: async (message: string, history: ChatMessage[], context?: unknown) => {
        const res = await apiFetch(`/api/advisor/chat`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ message, history, context })
        });
        if (!res.ok) throw new Error('Chat request failed');
        return readJson(res);
    },

    /** Exposed for diagnostics / debugging only */
    getBaseUrl: getApiBaseUrl,
};
