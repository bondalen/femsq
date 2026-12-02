package com.femsq.database.ipglog;

/**
 * Область (фаза) записи лога загрузки годовой ИП / Monf (C2 §3.5.4 · §6.8).
 */
public enum ImpIpgLoadLogScope {
    LOAD,
    FILE,
    PARSE,
    RECONCILE,
    GATE,
    STI,
    SH,
    APPLY,
    /** ProgPrep A–H Monf (§6.6.4–6.6.6). */
    PROGPREP,
    /** MERGE staging → UtPlP / LmMn@212 (§6.6.7). */
    MERGE,
    /** Sum compare / G-ip (§6.7). */
    COMPARE,
    SUMMARY
}
