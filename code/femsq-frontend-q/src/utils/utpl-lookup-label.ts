/**
 * Access-паритет лукапа помесячного плана (§6.13.1).
 *
 * Формат: `{ogaCode} {agNm} : {iuplNm} от {dd.MM.yyyy} · #{iuplKey}`
 */

/** Поля плана, достаточные для подписи. */
export interface UtPlLookupFields {
  iuplKey: number;
  iuplNm?: string | null;
  iuplDate?: string | null;
  iuplAg: number;
  ogaCode?: string | null;
  agNm?: string | null;
}

/**
 * Форматирует дату ISO/`yyyy-MM-dd` → `dd.MM.yyyy`.
 */
export function formatUtPlLookupDate(value: string | null | undefined): string | null {
  if (value == null || value === '') {
    return null;
  }
  const raw = value.trim();
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(raw);
  if (m) {
    return `${m[3]}.${m[2]}.${m[1]}`;
  }
  return raw;
}

/**
 * Подпись плана для QSelect / состава групп (Access `iuplgpPl`).
 */
export function formatUtPlLookupLabel(plan: UtPlLookupFields): string {
  const code = (plan.ogaCode ?? '').trim() || String(plan.iuplAg);
  const agent = (plan.agNm ?? '').trim() || '—';
  const name = (plan.iuplNm ?? '').trim() || '—';
  const date = formatUtPlLookupDate(plan.iuplDate);
  const datePart = date ? ` от ${date}` : '';
  return `${code} ${agent} : ${name}${datePart} · #${plan.iuplKey}`;
}
