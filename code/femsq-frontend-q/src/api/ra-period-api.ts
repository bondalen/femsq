/**
 * GraphQL API периодов RA (P2 2.1.0 / C2 §7.2).
 */
import { gql } from '@apollo/client/core';

import { apolloClient } from '@/plugins/apollo';
import { RequestError } from '@/api/http';
import type {
  RaPeriodDto,
  RaPeriodMonthLookupDto,
  RaPeriodSenderDto,
  RaPeriodWriteRequest,
  RaPeriodYearLookupDto
} from '@/types/construction-sites';

function wrapApolloError(error: unknown, operation: string): RequestError {
  const message = error instanceof Error ? error.message : `Ошибка GraphQL операции ${operation}`;
  return new RequestError(message, {
    status: 0,
    statusText: 'GraphQL',
    url: '/graphql',
    body: { operation }
  });
}

const RA_PERIOD_FIELDS = `
  key
  y
  m
  p
  rapDatePeriod
  label
  yyyy
  mCs
`;

const GET_RA_PERIODS = gql`
  query GetRaPeriods {
    raPeriods {
      ${RA_PERIOD_FIELDS}
    }
  }
`;

const GET_RA_PERIOD = gql`
  query GetRaPeriod($id: Int!) {
    raPeriod(id: $id) {
      ${RA_PERIOD_FIELDS}
    }
  }
`;

const GET_RA_PERIOD_YEAR_LOOKUPS = gql`
  query GetRaPeriodYearLookups {
    raPeriodYearLookups {
      yKey
      yyyy
    }
  }
`;

const GET_RA_PERIOD_MONTH_LOOKUPS = gql`
  query GetRaPeriodMonthLookups {
    raPeriodMonthLookups {
      mKey
      mCs
    }
  }
`;

const CREATE_RA_PERIOD = gql`
  mutation CreateRaPeriod($input: RaPeriodCreateRequest!) {
    createRaPeriod(input: $input) {
      ${RA_PERIOD_FIELDS}
    }
  }
`;

const UPDATE_RA_PERIOD = gql`
  mutation UpdateRaPeriod($id: Int!, $input: RaPeriodUpdateRequest!) {
    updateRaPeriod(id: $id, input: $input) {
      ${RA_PERIOD_FIELDS}
    }
  }
`;

const DELETE_RA_PERIOD = gql`
  mutation DeleteRaPeriod($id: Int!) {
    deleteRaPeriod(id: $id)
  }
`;

const GET_RA_PERIOD_SENDERS = gql`
  query GetRaPeriodSenders($periodKey: Int!) {
    raPeriodSenders(periodKey: $periodKey) {
      periodKey
      ogKey
      ogNm
      raCount
      rcCount
    }
  }
`;

/**
 * Список периодов.
 */
export async function listRaPeriods(): Promise<RaPeriodDto[]> {
  try {
    const result = await apolloClient.query<{ raPeriods: RaPeriodDto[] }>({
      query: GET_RA_PERIODS,
      fetchPolicy: 'network-only'
    });
    return result.data?.raPeriods ?? [];
  } catch (error) {
    throw wrapApolloError(error, 'GetRaPeriods');
  }
}

/**
 * Период по id.
 */
export async function getRaPeriod(id: number): Promise<RaPeriodDto | null> {
  try {
    const result = await apolloClient.query<{ raPeriod: RaPeriodDto | null }>({
      query: GET_RA_PERIOD,
      variables: { id },
      fetchPolicy: 'network-only'
    });
    return result.data?.raPeriod ?? null;
  } catch (error) {
    throw wrapApolloError(error, 'GetRaPeriod');
  }
}

/**
 * Lookup годов.
 */
export async function getRaPeriodYearLookups(): Promise<RaPeriodYearLookupDto[]> {
  try {
    const result = await apolloClient.query<{ raPeriodYearLookups: RaPeriodYearLookupDto[] }>({
      query: GET_RA_PERIOD_YEAR_LOOKUPS,
      fetchPolicy: 'network-only'
    });
    return result.data?.raPeriodYearLookups ?? [];
  } catch (error) {
    throw wrapApolloError(error, 'GetRaPeriodYearLookups');
  }
}

/**
 * Lookup месяцев.
 */
export async function getRaPeriodMonthLookups(): Promise<RaPeriodMonthLookupDto[]> {
  try {
    const result = await apolloClient.query<{ raPeriodMonthLookups: RaPeriodMonthLookupDto[] }>({
      query: GET_RA_PERIOD_MONTH_LOOKUPS,
      fetchPolicy: 'network-only'
    });
    return result.data?.raPeriodMonthLookups ?? [];
  } catch (error) {
    throw wrapApolloError(error, 'GetRaPeriodMonthLookups');
  }
}

/**
 * Создать период.
 */
export async function createRaPeriod(input: RaPeriodWriteRequest): Promise<RaPeriodDto> {
  try {
    const result = await apolloClient.mutate<{ createRaPeriod: RaPeriodDto }>({
      mutation: CREATE_RA_PERIOD,
      variables: { input }
    });
    const row = result.data?.createRaPeriod;
    if (!row) {
      throw new Error('createRaPeriod: пустой ответ');
    }
    return row;
  } catch (error) {
    throw wrapApolloError(error, 'CreateRaPeriod');
  }
}

/**
 * Обновить период.
 */
export async function updateRaPeriod(id: number, input: RaPeriodWriteRequest): Promise<RaPeriodDto> {
  try {
    const result = await apolloClient.mutate<{ updateRaPeriod: RaPeriodDto }>({
      mutation: UPDATE_RA_PERIOD,
      variables: { id, input }
    });
    const row = result.data?.updateRaPeriod;
    if (!row) {
      throw new Error('updateRaPeriod: пустой ответ');
    }
    return row;
  } catch (error) {
    throw wrapApolloError(error, 'UpdateRaPeriod');
  }
}

/**
 * Удалить период.
 */
export async function deleteRaPeriod(id: number): Promise<boolean> {
  try {
    const result = await apolloClient.mutate<{ deleteRaPeriod: boolean }>({
      mutation: DELETE_RA_PERIOD,
      variables: { id }
    });
    return result.data?.deleteRaPeriod === true;
  } catch (error) {
    throw wrapApolloError(error, 'DeleteRaPeriod');
  }
}

/**
 * Distinct отправители периода (ra ∪ ra_change).
 */
export async function listRaPeriodSenders(periodKey: number): Promise<RaPeriodSenderDto[]> {
  try {
    const result = await apolloClient.query<{ raPeriodSenders: RaPeriodSenderDto[] }>({
      query: GET_RA_PERIOD_SENDERS,
      variables: { periodKey },
      fetchPolicy: 'network-only'
    });
    return result.data?.raPeriodSenders ?? [];
  } catch (error) {
    throw wrapApolloError(error, 'GetRaPeriodSenders');
  }
}
