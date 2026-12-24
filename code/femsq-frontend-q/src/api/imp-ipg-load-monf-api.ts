/**
 * GraphQL API: помесячные Excel агентов (impIpgLoadMonf), C2 §6.4.
 */

import { gql } from '@apollo/client/core';

import { apolloClient } from '@/plugins/apollo';
import { RequestError } from './http';

/** Строка Monf. */
export interface ImpIpgLoadMonfDto {
  id: number;
  loadKey: number;
  utPlKey?: number | null;
  name: string;
  filePath?: string | null;
  sheet?: string | null;
  limColumn?: string | null;
  quarter: boolean;
  sumFirst?: number | null;
  note?: string | null;
  created?: string | null;
  logHtml?: string | null;
  /** §6.9.1: ALL | TRIPLET | CUSTOM:… (null=ALL). */
  stcFilter?: string | null;
  /** §6.9.3: якорь колонки филиала; пусто = не читать. */
  branchColumn?: string | null;
  /** §6.6.9.9: колонка кода (AF|32|заголовок); пусто = авто. */
  codeColumn?: string | null;
  /** §6.6.9.9: колонка имени/stCost; пусто = code+1. */
  nameColumn?: string | null;
}

/** Ввод создания. */
export interface CreateImpIpgLoadMonfInput {
  loadKey: number;
  utPlKey?: number | null;
  name: string;
  filePath?: string | null;
  sheet?: string | null;
  limColumn?: string | null;
  quarter?: boolean | null;
  sumFirst?: number | null;
  note?: string | null;
  branchColumn?: string | null;
  codeColumn?: string | null;
  nameColumn?: string | null;
}

/** Ввод обновления. */
export interface UpdateImpIpgLoadMonfInput {
  utPlKey?: number | null;
  name: string;
  filePath?: string | null;
  sheet?: string | null;
  limColumn?: string | null;
  quarter?: boolean | null;
  sumFirst?: number | null;
  note?: string | null;
  branchColumn?: string | null;
  codeColumn?: string | null;
  nameColumn?: string | null;
}

/** Строка staging parse (§6.5). */
export interface ImpIpgMonfParseRowDto {
  rowNo: number;
  cstCode: string;
  name?: string | null;
  limYear?: number | null;
  quarters?: (number | null)[] | null;
  months?: (number | null)[] | null;
  skipped: boolean;
  skipReason?: string | null;
}

/** Итог parse Monf. */
export interface ImpIpgMonfParseResultDto {
  monfKey: number;
  sheetName: string;
  filePath: string;
  codeColumn: number;
  limColumn: number;
  quarter: boolean;
  sumFirst: number;
  codeHits: number;
  loadedCount: number;
  skippedCount: number;
  /** Устарело: строки грузятся вкладками; Parse может не возвращать. */
  rows?: ImpIpgMonfParseRowDto[];
  logHtml?: string | null;
}

/** Итог MERGE Monf staging → UtPlP/LmMn (§6.6.7). */
export interface ImpIpgMonfApplyResultDto {
  monfKey: number;
  utPlKey: number;
  ipgKey: number;
  dryRun: boolean;
  /** Кандидаты ROOT+ipgPn до dedupe dual/block. */
  parsedCount: number;
  appliedCount: number;
  /** mergedInto skip (G). */
  unmatchedCount: number;
  /** dualSkip + blockHard. */
  ambiguousCount: number;
  errorCount: number;
  problems: string[];
  logHtml?: string | null;
}

const MONF_FIELDS = `
  id
  loadKey
  utPlKey
  name
  filePath
  sheet
  limColumn
  quarter
  sumFirst
  note
  created
  logHtml
  stcFilter
  branchColumn
  codeColumn
  nameColumn
`;

const UPDATE_MONF_STC_FILTER = gql`
  mutation UpdateImpIpgLoadMonfStcFilter($id: Int!, $stcFilter: String) {
    updateImpIpgLoadMonfStcFilter(id: $id, stcFilter: $stcFilter) {
      ${MONF_FIELDS}
    }
  }
`;

const IMP_IPG_LOAD_MONFS = gql`
  query ImpIpgLoadMonfs($ipgKey: Int!) {
    impIpgLoadMonfs(ipgKey: $ipgKey) {
      ${MONF_FIELDS}
    }
  }
`;

const IMP_IPG_LOAD_MONFS_BY_LOAD = gql`
  query ImpIpgLoadMonfsByLoad($loadKey: Int!) {
    impIpgLoadMonfsByLoad(loadKey: $loadKey) {
      ${MONF_FIELDS}
    }
  }
`;

const CREATE_IMP_IPG_LOAD_MONF = gql`
  mutation CreateImpIpgLoadMonf($input: CreateImpIpgLoadMonfInput!) {
    createImpIpgLoadMonf(input: $input) {
      ${MONF_FIELDS}
    }
  }
`;

const UPDATE_IMP_IPG_LOAD_MONF = gql`
  mutation UpdateImpIpgLoadMonf($id: Int!, $input: UpdateImpIpgLoadMonfInput!) {
    updateImpIpgLoadMonf(id: $id, input: $input) {
      ${MONF_FIELDS}
    }
  }
`;

const DELETE_IMP_IPG_LOAD_MONF = gql`
  mutation DeleteImpIpgLoadMonf($id: Int!) {
    deleteImpIpgLoadMonf(id: $id)
  }
`;

const PARSE_IMP_IPG_LOAD_MONF = gql`
  mutation ParseImpIpgLoadMonf($id: Int!, $filePath: String) {
    parseImpIpgLoadMonf(id: $id, filePath: $filePath) {
      monfKey
      sheetName
      filePath
      codeColumn
      limColumn
      quarter
      sumFirst
      codeHits
      loadedCount
      skippedCount
      logHtml
    }
  }
`;

const IMP_IPG_LOAD_MONF = gql`
  query ImpIpgLoadMonf($id: Int!) {
    impIpgLoadMonf(id: $id) {
      ${MONF_FIELDS}
    }
  }
`;

const APPLY_IMP_IPG_LOAD_MONF = gql`
  mutation ApplyImpIpgLoadMonf($id: Int!, $dryRun: Boolean) {
    applyImpIpgLoadMonf(id: $id, dryRun: $dryRun) {
      monfKey
      utPlKey
      ipgKey
      dryRun
      parsedCount
      appliedCount
      unmatchedCount
      ambiguousCount
      errorCount
      problems
      logHtml
    }
  }
`;

const PROG_PREP_IMP_IPG_LOAD_MONF = gql`
  mutation ProgPrepImpIpgLoadMonf($id: Int!) {
    progPrepImpIpgLoadMonf(id: $id) {
      monfKey
      ipgKey
      shCount
      persistedCount
      rootCount
      costCount
      skipCount
      stcStamped
      cstStamped
      ipgStamped
      ogStamped
      ogUnresolved
      gGroupCount
      gMergedCount
      hProcessed
      hFixed
      hBlocked
      orphanCount
      problems
      logHtml
    }
  }
`;

/** Строка обзора «Распознать cost» (§6.6.9 UX C). */
export interface ImpIpgMonfAggCostReviewRowDto {
  excelRow?: number | null;
  name?: string | null;
  stcKey?: number | null;
  role?: string | null;
  nameStatus: string;
  gridStatus: string;
  aggNum?: number | null;
  schemeKey?: number | null;
}

/** Итог «Распознать cost» B0+B1 (§6.6.9 UX C / .10 лог). */
export interface ImpIpgMonfAggCostRecognizeResultDto {
  monfKey: number;
  filter: string;
  aggWindowCount: number;
  inAggCount: number;
  stampedCount: number;
  skippedFilter: number;
  ambiguousCount: number;
  problems: string[];
  rows: ImpIpgMonfAggCostReviewRowDto[];
  logHtml?: string | null;
}

const RECOGNIZE_IMP_IPG_LOAD_MONF_AGG_COST = gql`
  mutation RecognizeImpIpgLoadMonfAggCost($id: Int!) {
    recognizeImpIpgLoadMonfAggCost(id: $id) {
      monfKey
      filter
      aggWindowCount
      inAggCount
      stampedCount
      skippedFilter
      ambiguousCount
      problems
      rows {
        excelRow
        name
        stcKey
        role
        nameStatus
        gridStatus
        aggNum
        schemeKey
      }
      logHtml
    }
  }
`;

/** Итог ProgPrep A–H (§6.6.4–6.6.6). */
export interface ImpIpgMonfProgPrepResultDto {
  monfKey: number;
  ipgKey: number;
  shCount: number;
  persistedCount: number;
  rootCount: number;
  costCount: number;
  skipCount: number;
  stcStamped: number;
  cstStamped: number;
  ipgStamped: number;
  ogStamped: number;
  ogUnresolved: number;
  gGroupCount: number;
  gMergedCount: number;
  hProcessed: number;
  hFixed: number;
  hBlocked: number;
  orphanCount: number;
  problems: string[];
  logHtml?: string | null;
}

/** Строка §6.7 compare. */
export interface ImpIpgMonfCompareRowDto {
  code: string;
  ipgpKey: number;
  excelLim?: number | null;
  utPlLim?: number | null;
  sumLm212?: number | null;
  smTtl?: number | null;
  diffSm?: number | null;
  axisTOk: boolean;
  excelOk: boolean;
  gipOk: boolean;
}

/** Итог §6.7 / §6.7.x Sum compare / G-ip / месяц×PART. */
export interface ImpIpgMonfCompareResultDto {
  monfKey: number;
  utPlKey: number;
  ipgKey: number;
  rowCount: number;
  axisTOkCount: number;
  excelOkCount: number;
  gipOkCount: number;
  partCount: number;
  partOkCount: number;
  axisCOkCount: number;
  axisCChecked: number;
  monthAxisOkCount: number;
  monthAxisChecked: number;
  rows: ImpIpgMonfCompareRowDto[];
  logHtml?: string | null;
  /** §6.11.9.4 тот же блок, что на «Покрытии → Итоги агента». */
  agentTotals?: ImpIpgMonfCoverageAgentTotalsDto | null;
}

/** Строка §6.11 / §6.11.5 покрытия Rslt. */
export interface ImpIpgMonfCoverageRowDto {
  ipgpKey: number;
  code: string;
  name?: string | null;
  agentName: string;
  schemeKey: number;
  schemeName?: string | null;
  smTtl?: number | null;
  iuplpKey?: number | null;
  utPlLim?: number | null;
  diffSm?: number | null;
  status: string;
  sumLm212?: number | null;
  sumParts?: number | null;
  axisTOk?: boolean | null;
  axisCOk?: boolean | null;
  sitePass: boolean;
  /** Taxonomy: MISS_SIBLING_PASS | MISS_ALONE | PASSPORT | GIP | DELTA_OTHER */
  failClass?: string | null;
  /** Контур N_excel: (code, scheme) в ROOT staging. */
  inExcel: boolean;
}

/** Сводка §6.11.6 агент×схема (Access GrAgSh). */
export interface ImpIpgMonfCoverageAgShRowDto {
  agentName: string;
  schemeKey: number;
  schemeName?: string | null;
  pointCount: number;
  coveredCount: number;
  missingCount: number;
  sitePassCount: number;
  sumSmTtl?: number | null;
  sumUtPlLim?: number | null;
  diffSm?: number | null;
  stubScheme: boolean;
  stubAfterPlan: boolean;
}

/** Итог §6.11 / §6.11.5–.6 покрытия (зерно + GrAgSh). */
export interface ImpIpgMonfCoverageResultDto {
  monfKey: number;
  utPlKey: number;
  ipgKey: number;
  rowCount: number;
  coveredCount: number;
  missingCount: number;
  okCount: number;
  deltaCount: number;
  sitePassCount: number;
  stubSchemePointCount: number;
  stubAfterPlanCount: number;
  excelRowCount: number;
  excelSitePassCount: number;
  /** PASSPORT ∧ inExcel — очередь паспортов (Sm null). */
  excelPassportCount: number;
  rows: ImpIpgMonfCoverageRowDto[];
  agShRows: ImpIpgMonfCoverageAgShRowDto[];
  /** §6.11.9.3 итоги агента. */
  agentTotals: ImpIpgMonfCoverageAgentTotalsDto;
}

/** Строка §6.11.9.3 «Итоги агента». */
export interface ImpIpgMonfCoverageAgentTotalsRowDto {
  role: string;
  excelRow?: number | null;
  stcKey?: number | null;
  name: string;
  inFilter: boolean;
  fileYear?: number | null;
  fileMonthSum?: number | null;
  utPlYear?: number | null;
  utPlMonthSum?: number | null;
  ipgPnYear?: number | null;
  diffFileUtPl?: number | null;
  diffFileIpgp?: number | null;
  yearMonthsDelta?: number | null;
  klass: string;
}

/** Месяц «Всего» §6.11.9.3. */
export interface ImpIpgMonfCoverageAgentTotalsMonthDto {
  month: number;
  file?: number | null;
  utPl?: number | null;
  diff?: number | null;
  klass: string;
}

/** Блок §6.11.9.3 «Покрытие → Итоги агента». */
export interface ImpIpgMonfCoverageAgentTotalsDto {
  verdict: string;
  verdictLabel: string;
  fileRefused: boolean;
  qCount: number;
  aCount: number;
  sCount: number;
  filterLabel?: string | null;
  totalExcelRow?: number | null;
  rows: ImpIpgMonfCoverageAgentTotalsRowDto[];
  months: ImpIpgMonfCoverageAgentTotalsMonthDto[];
  problemLines: string[];
}

const COMPARE_IMP_IPG_LOAD_MONF = gql`
  mutation CompareImpIpgLoadMonf($id: Int!) {
    compareImpIpgLoadMonf(id: $id) {
      monfKey
      utPlKey
      ipgKey
      rowCount
      axisTOkCount
      excelOkCount
      gipOkCount
      partCount
      partOkCount
      axisCOkCount
      axisCChecked
      monthAxisOkCount
      monthAxisChecked
      rows {
        code
        ipgpKey
        excelLim
        utPlLim
        sumLm212
        smTtl
        diffSm
        axisTOk
        excelOk
        gipOk
      }
      logHtml
      agentTotals {
        verdict
        verdictLabel
        fileRefused
        qCount
        aCount
        sCount
        filterLabel
        totalExcelRow
        problemLines
        rows {
          role
          excelRow
          stcKey
          name
          inFilter
          fileYear
          fileMonthSum
          utPlYear
          utPlMonthSum
          ipgPnYear
          diffFileUtPl
          diffFileIpgp
          yearMonthsDelta
          klass
        }
        months {
          month
          file
          utPl
          diff
          klass
        }
      }
    }
  }
`;

/**
 * Оборачивает ошибку Apollo в {@link RequestError}.
 */
function wrapApolloError(error: unknown, operation: string): RequestError {
  const message = error instanceof Error ? error.message : `Ошибка GraphQL операции ${operation}`;
  return new RequestError(message, {
    status: 0,
    statusText: 'GraphQL',
    url: '/graphql',
    body: { operation }
  });
}

/**
 * Список Monf текущей ИП.
 */
export async function fetchImpIpgLoadMonfs(ipgKey: number): Promise<ImpIpgLoadMonfDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONFS,
      variables: { ipgKey },
      fetchPolicy: 'network-only'
    });
    return (data?.impIpgLoadMonfs ?? []) as ImpIpgLoadMonfDto[];
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfs');
  }
}

/**
 * Monf одной сессии load.
 */
export async function fetchImpIpgLoadMonfsByLoad(
  loadKey: number
): Promise<ImpIpgLoadMonfDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONFS_BY_LOAD,
      variables: { loadKey },
      fetchPolicy: 'network-only'
    });
    return (data?.impIpgLoadMonfsByLoad ?? []) as ImpIpgLoadMonfDto[];
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfsByLoad');
  }
}

/**
 * Создать строку Monf.
 */
export async function createImpIpgLoadMonf(
  input: CreateImpIpgLoadMonfInput
): Promise<ImpIpgLoadMonfDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: CREATE_IMP_IPG_LOAD_MONF,
      variables: { input }
    });
    return data.createImpIpgLoadMonf as ImpIpgLoadMonfDto;
  } catch (error) {
    throw wrapApolloError(error, 'createImpIpgLoadMonf');
  }
}

/**
 * Обновить строку Monf.
 */
export async function updateImpIpgLoadMonf(
  id: number,
  input: UpdateImpIpgLoadMonfInput
): Promise<ImpIpgLoadMonfDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: UPDATE_IMP_IPG_LOAD_MONF,
      variables: { id, input }
    });
    return data.updateImpIpgLoadMonf as ImpIpgLoadMonfDto;
  } catch (error) {
    throw wrapApolloError(error, 'updateImpIpgLoadMonf');
  }
}

/**
 * Удалить строку Monf.
 */
export async function deleteImpIpgLoadMonf(id: number): Promise<boolean> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: DELETE_IMP_IPG_LOAD_MONF,
      variables: { id }
    });
    return Boolean(data?.deleteImpIpgLoadMonf);
  } catch (error) {
    throw wrapApolloError(error, 'deleteImpIpgLoadMonf');
  }
}

/**
 * Одна строка Monf (для опроса logHtml во время Parse).
 */
export async function fetchImpIpgLoadMonf(id: number): Promise<ImpIpgLoadMonfDto | null> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF,
      variables: { id },
      fetchPolicy: 'network-only'
    });
    return (data.impIpgLoadMonf as ImpIpgLoadMonfDto | null) ?? null;
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonf');
  }
}

/**
 * Parse Monf (§6.10): staging в БД + logHtml; строки — через вкладки / fetchRows.
 */
export async function parseImpIpgLoadMonf(
  id: number,
  filePath?: string | null
): Promise<ImpIpgMonfParseResultDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: PARSE_IMP_IPG_LOAD_MONF,
      variables: { id, filePath: filePath || null }
    });
    return data.parseImpIpgLoadMonf as ImpIpgMonfParseResultDto;
  } catch (error) {
    throw wrapApolloError(error, 'parseImpIpgLoadMonf');
  }
}

/**
 * Apply Monf → UtPlP / LmMn@212 (§6.6).
 */
export async function applyImpIpgLoadMonf(
  id: number,
  dryRun?: boolean | null
): Promise<ImpIpgMonfApplyResultDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: APPLY_IMP_IPG_LOAD_MONF,
      variables: { id, dryRun: dryRun ?? false }
    });
    return data.applyImpIpgLoadMonf as ImpIpgMonfApplyResultDto;
  } catch (error) {
    throw wrapApolloError(error, 'applyImpIpgLoadMonf');
  }
}

/**
 * ProgPrep A–F: persist fSh + stamps stc/cst/ipg (§6.6.4).
 */
export async function progPrepImpIpgLoadMonf(
  id: number
): Promise<ImpIpgMonfProgPrepResultDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: PROG_PREP_IMP_IPG_LOAD_MONF,
      variables: { id }
    });
    return data.progPrepImpIpgLoadMonf as ImpIpgMonfProgPrepResultDto;
  } catch (error) {
    throw wrapApolloError(error, 'progPrepImpIpgLoadMonf');
  }
}

/**
 * UX C §6.6.9: итеративное «Распознать cost» (B0+B1).
 */
export async function recognizeImpIpgLoadMonfAggCost(
  id: number
): Promise<ImpIpgMonfAggCostRecognizeResultDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: RECOGNIZE_IMP_IPG_LOAD_MONF_AGG_COST,
      variables: { id }
    });
    return data.recognizeImpIpgLoadMonfAggCost as ImpIpgMonfAggCostRecognizeResultDto;
  } catch (error) {
    throw wrapApolloError(error, 'recognizeImpIpgLoadMonfAggCost');
  }
}

/**
 * Sum compare / G-ip после MERGE (§6.7).
 */
export async function compareImpIpgLoadMonf(
  id: number
): Promise<ImpIpgMonfCompareResultDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: COMPARE_IMP_IPG_LOAD_MONF,
      variables: { id }
    });
    return data.compareImpIpgLoadMonf as ImpIpgMonfCompareResultDto;
  } catch (error) {
    throw wrapApolloError(error, 'compareImpIpgLoadMonf');
  }
}

const IMP_IPG_LOAD_MONF_COVERAGE = gql`
  query ImpIpgLoadMonfCoverage($id: Int!) {
    impIpgLoadMonfCoverage(id: $id) {
      monfKey
      utPlKey
      ipgKey
      rowCount
      coveredCount
      missingCount
      okCount
      deltaCount
      sitePassCount
      stubSchemePointCount
      stubAfterPlanCount
      excelRowCount
      excelSitePassCount
      excelPassportCount
      rows {
        ipgpKey
        code
        name
        agentName
        schemeKey
        schemeName
        smTtl
        iuplpKey
        utPlLim
        diffSm
        status
        sumLm212
        sumParts
        axisTOk
        axisCOk
        sitePass
        failClass
        inExcel
      }
      agShRows {
        agentName
        schemeKey
        schemeName
        pointCount
        coveredCount
        missingCount
        sitePassCount
        sumSmTtl
        sumUtPlLim
        diffSm
        stubScheme
        stubAfterPlan
      }
      agentTotals {
        verdict
        verdictLabel
        fileRefused
        qCount
        aCount
        sCount
        filterLabel
        totalExcelRow
        problemLines
        rows {
          role
          excelRow
          stcKey
          name
          inFilter
          fileYear
          fileMonthSum
          utPlYear
          utPlMonthSum
          ipgPnYear
          diffFileUtPl
          diffFileIpgp
          yearMonthsDelta
          klass
        }
        months {
          month
          file
          utPl
          diff
          klass
        }
      }
    }
  }
`;

/**
 * §6.11 покрытие Rslt: все ipgPn ИП vs UtPlP Monf (lazy).
 */
export async function fetchImpIpgLoadMonfCoverage(
  id: number
): Promise<ImpIpgMonfCoverageResultDto> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF_COVERAGE,
      variables: { id },
      fetchPolicy: 'network-only'
    });
    return data.impIpgLoadMonfCoverage as ImpIpgMonfCoverageResultDto;
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfCoverage');
  }
}

/** Состав агрегации файла без фильтра. */
export interface MonfAggCompositionDto {
  monfKey: number;
  stcKeys: number[];
  unmatchedNames: string[];
  ambiguousNames: string[];
}

const MONF_AGG_COMPOSITION = gql`
  query MonfAggComposition($monfKey: Int!) {
    monfAggComposition(monfKey: $monfKey) {
      monfKey
      stcKeys
      unmatchedNames
      ambiguousNames
    }
  }
`;

/**
 * Состав окон агрегации текущего файла без отсечения фильтром.
 */
export async function fetchMonfAggComposition(monfKey: number): Promise<MonfAggCompositionDto> {
  try {
    const { data } = await apolloClient.query({
      query: MONF_AGG_COMPOSITION,
      variables: { monfKey },
      fetchPolicy: 'network-only'
    });
    return data.monfAggComposition as MonfAggCompositionDto;
  } catch (error) {
    throw wrapApolloError(error, 'monfAggComposition');
  }
}

/**
 * §6.9.1.4: профиль фильтра PART stCost.
 */
export async function updateImpIpgLoadMonfStcFilter(
  id: number,
  stcFilter: string | null
): Promise<ImpIpgLoadMonfDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: UPDATE_MONF_STC_FILTER,
      variables: { id, stcFilter }
    });
    return data.updateImpIpgLoadMonfStcFilter as ImpIpgLoadMonfDto;
  } catch (error) {
    throw wrapApolloError(error, 'updateImpIpgLoadMonfStcFilter');
  }
}

/** Окно схемы fSh (§6.6.3 / §6.12). */
export interface ImpIpgLoadMonfShDto {
  id: number;
  monfKey: number;
  schemeKey: number;
  num: number;
  startRow: number;
  endRow: number;
  note?: string | null;
  created?: string | null;
}

export interface CreateImpIpgLoadMonfShInput {
  monfKey: number;
  schemeKey: number;
  num?: number | null;
  startRow: number;
  endRow: number;
  note?: string | null;
}

export interface UpdateImpIpgLoadMonfShInput {
  schemeKey: number;
  num?: number | null;
  startRow: number;
  endRow: number;
  note?: string | null;
}

const IMP_IPG_LOAD_MONF_SHS = gql`
  query ImpIpgLoadMonfShs($monfKey: Int!) {
    impIpgLoadMonfShs(monfKey: $monfKey) {
      id
      monfKey
      schemeKey
      num
      startRow
      endRow
      note
      created
    }
  }
`;

const CREATE_IMP_IPG_LOAD_MONF_SH = gql`
  mutation CreateImpIpgLoadMonfSh($input: CreateImpIpgLoadMonfShInput!) {
    createImpIpgLoadMonfSh(input: $input) {
      id
      monfKey
      schemeKey
      num
      startRow
      endRow
      note
      created
    }
  }
`;

const UPDATE_IMP_IPG_LOAD_MONF_SH = gql`
  mutation UpdateImpIpgLoadMonfSh($id: Int!, $input: UpdateImpIpgLoadMonfShInput!) {
    updateImpIpgLoadMonfSh(id: $id, input: $input) {
      id
      monfKey
      schemeKey
      num
      startRow
      endRow
      note
      created
    }
  }
`;

const DELETE_IMP_IPG_LOAD_MONF_SH = gql`
  mutation DeleteImpIpgLoadMonfSh($id: Int!) {
    deleteImpIpgLoadMonfSh(id: $id)
  }
`;

/** Список окон схем Monf. */
export async function fetchImpIpgLoadMonfShs(
  monfKey: number
): Promise<ImpIpgLoadMonfShDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF_SHS,
      variables: { monfKey },
      fetchPolicy: 'network-only'
    });
    return (data?.impIpgLoadMonfShs ?? []) as ImpIpgLoadMonfShDto[];
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfShs');
  }
}

/** Создать окно схемы. */
export async function createImpIpgLoadMonfSh(
  input: CreateImpIpgLoadMonfShInput
): Promise<ImpIpgLoadMonfShDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: CREATE_IMP_IPG_LOAD_MONF_SH,
      variables: { input }
    });
    return data.createImpIpgLoadMonfSh as ImpIpgLoadMonfShDto;
  } catch (error) {
    throw wrapApolloError(error, 'createImpIpgLoadMonfSh');
  }
}

/** Обновить окно схемы. */
export async function updateImpIpgLoadMonfSh(
  id: number,
  input: UpdateImpIpgLoadMonfShInput
): Promise<ImpIpgLoadMonfShDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: UPDATE_IMP_IPG_LOAD_MONF_SH,
      variables: { id, input }
    });
    return data.updateImpIpgLoadMonfSh as ImpIpgLoadMonfShDto;
  } catch (error) {
    throw wrapApolloError(error, 'updateImpIpgLoadMonfSh');
  }
}

/** Удалить окно схемы. */
export async function deleteImpIpgLoadMonfSh(id: number): Promise<boolean> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: DELETE_IMP_IPG_LOAD_MONF_SH,
      variables: { id }
    });
    return Boolean(data?.deleteImpIpgLoadMonfSh);
  } catch (error) {
    throw wrapApolloError(error, 'deleteImpIpgLoadMonfSh');
  }
}

/** AGG-окно cost (§6.6.9). */
export interface ImpIpgLoadMonfAggDto {
  id: number;
  monfKey: number;
  /** null — общий блок агента. */
  schemeKey?: number | null;
  num: number;
  startRow: number;
  endRow: number;
  note?: string | null;
  created?: string | null;
}

export interface CreateImpIpgLoadMonfAggInput {
  monfKey: number;
  schemeKey?: number | null;
  num?: number | null;
  startRow: number;
  endRow: number;
  note?: string | null;
}

export interface UpdateImpIpgLoadMonfAggInput {
  schemeKey?: number | null;
  num?: number | null;
  startRow: number;
  endRow: number;
  note?: string | null;
}

const IMP_IPG_LOAD_MONF_AGGS = gql`
  query ImpIpgLoadMonfAggs($monfKey: Int!) {
    impIpgLoadMonfAggs(monfKey: $monfKey) {
      id
      monfKey
      schemeKey
      num
      startRow
      endRow
      note
      created
    }
  }
`;

const CREATE_IMP_IPG_LOAD_MONF_AGG = gql`
  mutation CreateImpIpgLoadMonfAgg($input: CreateImpIpgLoadMonfAggInput!) {
    createImpIpgLoadMonfAgg(input: $input) {
      id
      monfKey
      schemeKey
      num
      startRow
      endRow
      note
      created
    }
  }
`;

const UPDATE_IMP_IPG_LOAD_MONF_AGG = gql`
  mutation UpdateImpIpgLoadMonfAgg($id: Int!, $input: UpdateImpIpgLoadMonfAggInput!) {
    updateImpIpgLoadMonfAgg(id: $id, input: $input) {
      id
      monfKey
      schemeKey
      num
      startRow
      endRow
      note
      created
    }
  }
`;

const DELETE_IMP_IPG_LOAD_MONF_AGG = gql`
  mutation DeleteImpIpgLoadMonfAgg($id: Int!) {
    deleteImpIpgLoadMonfAgg(id: $id)
  }
`;

/** Staging-строка cost ∈ AGG (ags.impIpgLoadMonfAggRow), C2 §6.6.9.5 / .7. */
export interface ImpIpgLoadMonfAggRowDto {
  id: number;
  monfKey: number;
  aggKey: number;
  excelRow: number;
  name?: string | null;
  code?: string | null;
  limYear?: number | null;
  stcKey?: number | null;
  /** AUTO | MANUAL */
  stcSource: string;
  stcAutoKey?: number | null;
  nameStatus: string;
  gridStatus: string;
  created?: string | null;
  domainPath?: string | null;
  domainDepth?: number | null;
  missingParentKey?: number | null;
  missingParentName?: string | null;
  actionHint?: string | null;
  /** COST | TOTAL */
  role?: string | null;
  months?: Array<number | null> | null;
}

const AGG_ROW_FIELDS = `
  id
  monfKey
  aggKey
  excelRow
  name
  code
  limYear
  stcKey
  stcSource
  stcAutoKey
  nameStatus
  gridStatus
  created
  domainPath
  domainDepth
  missingParentKey
  missingParentName
  actionHint
  role
  months
`;

const IMP_IPG_LOAD_MONF_AGG_ROWS = gql`
  query ImpIpgLoadMonfAggRows($monfKey: Int, $aggKey: Int) {
    impIpgLoadMonfAggRows(monfKey: $monfKey, aggKey: $aggKey) {
      ${AGG_ROW_FIELDS}
    }
  }
`;

const SET_IMP_IPG_LOAD_MONF_AGG_ROW_STC = gql`
  mutation SetImpIpgLoadMonfAggRowStc($id: Int!, $stcKey: Int, $resetToAuto: Boolean) {
    setImpIpgLoadMonfAggRowStc(id: $id, stcKey: $stcKey, resetToAuto: $resetToAuto) {
      ${AGG_ROW_FIELDS}
    }
  }
`;

/** Список AGG-окон Monf. */
export async function fetchImpIpgLoadMonfAggs(
  monfKey: number
): Promise<ImpIpgLoadMonfAggDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF_AGGS,
      variables: { monfKey },
      fetchPolicy: 'network-only'
    });
    return (data?.impIpgLoadMonfAggs ?? []) as ImpIpgLoadMonfAggDto[];
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfAggs');
  }
}

/**
 * Staging cost ∈ AGG (обзор после «Распознать» / F5).
 * Нужен {@code monfKey} или {@code aggKey}.
 */
export async function fetchImpIpgLoadMonfAggRows(params: {
  monfKey?: number | null;
  aggKey?: number | null;
}): Promise<ImpIpgLoadMonfAggRowDto[]> {
  const monfKey = params.monfKey ?? null;
  const aggKey = params.aggKey ?? null;
  if (monfKey == null && aggKey == null) {
    throw new RequestError('Нужен monfKey или aggKey', 400);
  }
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF_AGG_ROWS,
      variables: { monfKey, aggKey },
      fetchPolicy: 'network-only'
    });
    return (data?.impIpgLoadMonfAggRows ?? []) as ImpIpgLoadMonfAggRowDto[];
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfAggRows');
  }
}

/**
 * Ручной выбор / сброс stcKey на AggRow (§6.6.9.7).
 * После вызова обновите весь список AggRow (id мог смениться после clear+insert).
 */
export async function setImpIpgLoadMonfAggRowStc(params: {
  id: number;
  stcKey?: number | null;
  resetToAuto?: boolean;
}): Promise<ImpIpgLoadMonfAggRowDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: SET_IMP_IPG_LOAD_MONF_AGG_ROW_STC,
      variables: {
        id: params.id,
        stcKey: params.stcKey ?? null,
        resetToAuto: params.resetToAuto ?? false
      }
    });
    return data.setImpIpgLoadMonfAggRowStc as ImpIpgLoadMonfAggRowDto;
  } catch (error) {
    throw wrapApolloError(error, 'setImpIpgLoadMonfAggRowStc');
  }
}

/** Создать AGG-окно. */
export async function createImpIpgLoadMonfAgg(
  input: CreateImpIpgLoadMonfAggInput
): Promise<ImpIpgLoadMonfAggDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: CREATE_IMP_IPG_LOAD_MONF_AGG,
      variables: { input }
    });
    return data.createImpIpgLoadMonfAgg as ImpIpgLoadMonfAggDto;
  } catch (error) {
    throw wrapApolloError(error, 'createImpIpgLoadMonfAgg');
  }
}

/** Обновить AGG-окно. */
export async function updateImpIpgLoadMonfAgg(
  id: number,
  input: UpdateImpIpgLoadMonfAggInput
): Promise<ImpIpgLoadMonfAggDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: UPDATE_IMP_IPG_LOAD_MONF_AGG,
      variables: { id, input }
    });
    return data.updateImpIpgLoadMonfAgg as ImpIpgLoadMonfAggDto;
  } catch (error) {
    throw wrapApolloError(error, 'updateImpIpgLoadMonfAgg');
  }
}

/** Удалить AGG-окно. */
export async function deleteImpIpgLoadMonfAgg(id: number): Promise<boolean> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: DELETE_IMP_IPG_LOAD_MONF_AGG,
      variables: { id }
    });
    return Boolean(data?.deleteImpIpgLoadMonfAgg);
  } catch (error) {
    throw wrapApolloError(error, 'deleteImpIpgLoadMonfAgg');
  }
}

/** Строка основной промежуточной таблицы Parse. */
export interface ImpIpgLoadMonfRowDto {
  id: number;
  monfKey: number;
  shKey: number;
  excelRow: number;
  code: string | null;
  name: string | null;
  limYear: number | null;
  role: string | null;
  note: string | null;
}

/** Строка хвоста «На проверку» (RowRev). */
export interface ImpIpgLoadMonfRowRevDto {
  id: number;
  monfKey: number;
  shKey: number;
  excelRow: number;
  code: string | null;
  name: string | null;
  limYear: number | null;
  reason: string;
  note: string | null;
}

const IMP_IPG_LOAD_MONF_ROWS = gql`
  query ImpIpgLoadMonfRows($monfKey: Int) {
    impIpgLoadMonfRows(monfKey: $monfKey) {
      id
      monfKey
      shKey
      excelRow
      code
      name
      limYear
      role
      note
    }
  }
`;

const IMP_IPG_LOAD_MONF_ROW_REVS = gql`
  query ImpIpgLoadMonfRowRevs($monfKey: Int) {
    impIpgLoadMonfRowRevs(monfKey: $monfKey) {
      id
      monfKey
      shKey
      excelRow
      code
      name
      limYear
      reason
      note
    }
  }
`;

/** Основной staging Monf после «Разобрать». */
export async function fetchImpIpgLoadMonfRows(
  monfKey: number
): Promise<ImpIpgLoadMonfRowDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF_ROWS,
      variables: { monfKey },
      fetchPolicy: 'network-only'
    });
    return (data?.impIpgLoadMonfRows ?? []) as ImpIpgLoadMonfRowDto[];
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfRows');
  }
}

/** Хвост RowRev «На проверку». */
export async function fetchImpIpgLoadMonfRowRevs(
  monfKey: number
): Promise<ImpIpgLoadMonfRowRevDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF_ROW_REVS,
      variables: { monfKey },
      fetchPolicy: 'network-only'
    });
    return (data?.impIpgLoadMonfRowRevs ?? []) as ImpIpgLoadMonfRowRevDto[];
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfRowRevs');
  }
}

/** Кандидат ROOT-носитель для корзины 2. */
export interface ImpIpgMonfPassportStagingRefDto {
  rowKey: number;
  excelRow: number;
  shKey: number;
  name: string | null;
  limYear: number | null;
  ogKey: number | null;
  label: string;
}

/** Строка очереди паспортов (корзина 2). C2 §6.6.9.13.1. */
export interface ImpIpgMonfPassportBasket2RowDto {
  rowKey: string;
  view: string;
  code: string | null;
  ipgpKey: number | null;
  ipgPnLabel: string | null;
  smTtl: number | null;
  stagingRowKey: number | null;
  stagingExcelRow: number | null;
  stagingShKey: number | null;
  stagingLabel: string | null;
  limExcel: number | null;
  delta: number | null;
  candidatesCount: number;
  candidates: ImpIpgMonfPassportStagingRefDto[];
  status: string;
  schemeKey: number | null;
  schemeName: string | null;
}

/** Строка аудита «прочего» (корзина 4). */
export interface ImpIpgMonfPassportBasket4RowDto {
  rowKey: string;
  excelRow: number;
  shKey: number;
  role: string | null;
  code: string | null;
  name: string | null;
  limYear: number | null;
  stcKey: number | null;
  hint: string | null;
  schemeKey: number | null;
  schemeName: string | null;
}

/** Сводка корзин 2/4 после ProgPrep. */
export interface ImpIpgMonfPassportBasketsDto {
  monfKey: number;
  ipgKey: number;
  basket2Count: number;
  basket4Count: number;
  basket2: ImpIpgMonfPassportBasket2RowDto[];
  basket4: ImpIpgMonfPassportBasket4RowDto[];
}

const IMP_IPG_LOAD_MONF_PASSPORT_BASKETS = gql`
  query ImpIpgLoadMonfPassportBaskets($monfKey: Int!) {
    impIpgLoadMonfPassportBaskets(monfKey: $monfKey) {
      monfKey
      ipgKey
      basket2Count
      basket4Count
      basket2 {
        rowKey
        view
        code
        ipgpKey
        ipgPnLabel
        smTtl
        stagingRowKey
        stagingExcelRow
        stagingShKey
        stagingLabel
        limExcel
        delta
        candidatesCount
        candidates {
          rowKey
          excelRow
          shKey
          name
          limYear
          ogKey
          label
        }
        status
        schemeKey
        schemeName
      }
      basket4 {
        rowKey
        excelRow
        shKey
        role
        code
        name
        limYear
        stcKey
        hint
        schemeKey
        schemeName
      }
    }
  }
`;

/** Корзины 2 (очередь) и 4 (аудит) после «Подготовить». */
export async function fetchImpIpgLoadMonfPassportBaskets(
  monfKey: number
): Promise<ImpIpgMonfPassportBasketsDto> {
  try {
    const { data } = await apolloClient.query({
      query: IMP_IPG_LOAD_MONF_PASSPORT_BASKETS,
      variables: { monfKey },
      fetchPolicy: 'network-only'
    });
    return data.impIpgLoadMonfPassportBaskets as ImpIpgMonfPassportBasketsDto;
  } catch (error) {
    throw wrapApolloError(error, 'impIpgLoadMonfPassportBaskets');
  }
}

/** Итог «Принять lim из ipgPn» (§6.6.9.13.3). */
export interface ImpIpgMonfPassportAcceptLimResultDto {
  monfKey: number;
  ipgpKey: number;
  stagingRowKey: number;
  limBefore: number | null;
  limAfter: number | null;
  deltaApplied: number | null;
  seMonthIndex: number | null;
  seKind: string;
  partBound: number;
  blocked: boolean;
  message: string;
  baskets: ImpIpgMonfPassportBasketsDto;
}

const ACCEPT_IMP_IPG_LOAD_MONF_PASSPORT_LIM = gql`
  mutation AcceptImpIpgLoadMonfPassportLim(
    $monfKey: Int!
    $ipgpKey: Int!
    $stagingRowKey: Int!
  ) {
    acceptImpIpgLoadMonfPassportLim(
      monfKey: $monfKey
      ipgpKey: $ipgpKey
      stagingRowKey: $stagingRowKey
    ) {
      monfKey
      ipgpKey
      stagingRowKey
      limBefore
      limAfter
      deltaApplied
      seMonthIndex
      seKind
      partBound
      blocked
      message
      baskets {
        monfKey
        ipgKey
        basket2Count
        basket4Count
        basket2 {
          rowKey
          view
          code
          ipgpKey
          ipgPnLabel
          smTtl
          stagingRowKey
          stagingExcelRow
          stagingShKey
          stagingLabel
          limExcel
          delta
          candidatesCount
          candidates {
            rowKey
            excelRow
            shKey
            name
            limYear
            ogKey
            label
          }
          status
          schemeKey
          schemeName
        }
        basket4 {
          rowKey
          excelRow
          shKey
          role
          code
          name
          limYear
          stcKey
          hint
          schemeKey
          schemeName
        }
      }
    }
  }
`;

/** Принять lim из ipgPn (SmTtl) + SE + stamp + PART. */
export async function acceptImpIpgLoadMonfPassportLim(
  monfKey: number,
  ipgpKey: number,
  stagingRowKey: number
): Promise<ImpIpgMonfPassportAcceptLimResultDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: ACCEPT_IMP_IPG_LOAD_MONF_PASSPORT_LIM,
      variables: { monfKey, ipgpKey, stagingRowKey }
    });
    return data.acceptImpIpgLoadMonfPassportLim as ImpIpgMonfPassportAcceptLimResultDto;
  } catch (error) {
    throw wrapApolloError(error, 'acceptImpIpgLoadMonfPassportLim');
  }
}
