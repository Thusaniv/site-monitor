package com.monitor.model;

public enum SiteStatus {
    HEALTHY,         // 🟢 Site reachable and Login succeeded
    LOGIN_FAILED,    // 🟡 Site reachable, but login failed / credentials invalid
    DOWN,            // 🔴 Server unreachable, HTTP 500/502/503/504, or Connection Timed Out
    PENDING          // ⚪ Not checked yet
}

