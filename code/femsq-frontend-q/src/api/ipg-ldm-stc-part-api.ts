/**
 * GraphQL API: профили PART stCost (ipgLdMStcPart), C2 §6.13.3 · §6.10.9.3.2c.
 */

import { gql } from '@apollo/client/core';

import { apolloClient } from '@/plugins/apollo';
import { RequestError } from './http';

/** Узел состава с ролью сложения. */
export interface IpgLdMStcPartMemberDto {
  stcKey: number;
  role?: string | null;
  parentStc?: number | null;
}

/** Профиль PART. */
export interface IpgLdMStcPartDto {
  id: number;
  name: string;
  note?: string | null;
  created?: string | null;
  loadAll?: boolean | null;
  stcKeys: number[];
  members?: IpgLdMStcPartMemberDto[] | null;
  checkEnabled?: boolean | null;
}

/** Ввод шапки профиля. */
export interface IpgLdMStcPartHeaderInput {
  name: string;
  note?: string | null;
}

/** Ввод узла состава. */
export interface IpgLdMStcPartMemberInput {
  stcKey: number;
  role?: string | null;
  parentStc?: number | null;
}

/** Результат проверки фильтра. */
export interface IpgLdMStcPartValidationDto {
  ok: boolean;
  errors: string[];
  members?: IpgLdMStcPartMemberDto[] | null;
}

/** Боевая cost-net экрана фильтра. */
export interface MonfCostNetDto {
  stnKey: number;
  stnName: string;
  stnRoot: number;
}

/** Узел loadable stCost для выбора состава / модалки домена. */
export interface MonfLoadableStcNodeDto {
  stcKey: number;
  parentKey?: number | null;
  name?: string | null;
  level?: number | null;
  triplet?: boolean | null;
  /** Все имена узла (stCostNm). */
  names?: string[] | null;
}

const PART_FIELDS = `
  id
  name
  note
  created
  loadAll
  stcKeys
  checkEnabled
  members {
    stcKey
    role
    parentStc
  }
`;

const IPG_LDM_STC_PARTS = gql`
  query IpgLdMStcParts {
    ipgLdMStcParts {
      ${PART_FIELDS}
    }
  }
`;

const CREATE_IPG_LDM_STC_PART = gql`
  mutation CreateIpgLdMStcPart($input: CreateIpgLdMStcPartInput!) {
    createIpgLdMStcPart(input: $input) {
      ${PART_FIELDS}
    }
  }
`;

const UPDATE_IPG_LDM_STC_PART = gql`
  mutation UpdateIpgLdMStcPart($id: Int!, $input: UpdateIpgLdMStcPartInput!) {
    updateIpgLdMStcPart(id: $id, input: $input) {
      ${PART_FIELDS}
    }
  }
`;

const ADD_IPG_LDM_STC_PART_MEMBER = gql`
  mutation AddIpgLdMStcPartMember($partId: Int!, $stcKey: Int!) {
    addIpgLdMStcPartMember(partId: $partId, stcKey: $stcKey) {
      ${PART_FIELDS}
    }
  }
`;

const REMOVE_IPG_LDM_STC_PART_MEMBER = gql`
  mutation RemoveIpgLdMStcPartMember($partId: Int!, $stcKey: Int!) {
    removeIpgLdMStcPartMember(partId: $partId, stcKey: $stcKey) {
      ${PART_FIELDS}
    }
  }
`;

const SAVE_IPG_LDM_STC_PART_MEMBERS = gql`
  mutation SaveIpgLdMStcPartMembers(
    $partId: Int!
    $loadAll: Boolean!
    $members: [IpgLdMStcPartMemberInput!]!
  ) {
    saveIpgLdMStcPartMembers(partId: $partId, loadAll: $loadAll, members: $members) {
      ${PART_FIELDS}
    }
  }
`;

const VALIDATE_IPG_LDM_STC_PART_MEMBERS = gql`
  query ValidateIpgLdMStcPartMembers($members: [IpgLdMStcPartMemberInput!]!) {
    validateIpgLdMStcPartMembers(members: $members) {
      ok
      errors
      members {
        stcKey
        role
        parentStc
      }
    }
  }
`;

const DELETE_IPG_LDM_STC_PART = gql`
  mutation DeleteIpgLdMStcPart($id: Int!) {
    deleteIpgLdMStcPart(id: $id)
  }
`;

const MONF_LOADABLE_STC_COSTS = gql`
  query MonfLoadableStCosts($stNetKey: Int) {
    monfLoadableStCosts(stNetKey: $stNetKey) {
      stcKey
      parentKey
      name
      level
      triplet
      names
    }
  }
`;

const MONF_COST_NET = gql`
  query MonfCostNet {
    monfCostNet {
      stnKey
      stnName
      stnRoot
    }
  }
`;

function toError(err: unknown): RequestError {
  if (err instanceof RequestError) {
    return err;
  }
  const message = err instanceof Error ? err.message : String(err);
  return new RequestError(message, 0);
}

/**
 * Список профилей PART.
 */
export async function fetchIpgLdMStcParts(): Promise<IpgLdMStcPartDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IPG_LDM_STC_PARTS,
      fetchPolicy: 'network-only'
    });
    return (data?.ipgLdMStcParts ?? []) as IpgLdMStcPartDto[];
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Создать профиль (шапка; без состава).
 */
export async function createIpgLdMStcPart(
  input: IpgLdMStcPartHeaderInput
): Promise<IpgLdMStcPartDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: CREATE_IPG_LDM_STC_PART,
      variables: { input: { name: input.name, note: input.note ?? null, stcKeys: [] } }
    });
    return data.createIpgLdMStcPart as IpgLdMStcPartDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Обновить шапку профиля.
 */
export async function updateIpgLdMStcPart(
  id: number,
  input: IpgLdMStcPartHeaderInput
): Promise<IpgLdMStcPartDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: UPDATE_IPG_LDM_STC_PART,
      variables: { id, input: { name: input.name, note: input.note ?? null } }
    });
    return data.updateIpgLdMStcPart as IpgLdMStcPartDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Добавить stcKey в состав профиля.
 */
export async function addIpgLdMStcPartMember(
  partId: number,
  stcKey: number
): Promise<IpgLdMStcPartDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: ADD_IPG_LDM_STC_PART_MEMBER,
      variables: { partId, stcKey }
    });
    return data.addIpgLdMStcPartMember as IpgLdMStcPartDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Убрать stcKey из состава профиля.
 */
export async function removeIpgLdMStcPartMember(
  partId: number,
  stcKey: number
): Promise<IpgLdMStcPartDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: REMOVE_IPG_LDM_STC_PART_MEMBER,
      variables: { partId, stcKey }
    });
    return data.removeIpgLdMStcPartMember as IpgLdMStcPartDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Сохранить дерево ролей после проверки сетки.
 */
export async function saveIpgLdMStcPartMembers(
  partId: number,
  loadAll: boolean,
  members: IpgLdMStcPartMemberInput[]
): Promise<IpgLdMStcPartDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: SAVE_IPG_LDM_STC_PART_MEMBERS,
      variables: { partId, loadAll, members }
    });
    return data.saveIpgLdMStcPartMembers as IpgLdMStcPartDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Проверить фильтр сложения без записи.
 */
export async function validateIpgLdMStcPartMembers(
  members: IpgLdMStcPartMemberInput[]
): Promise<IpgLdMStcPartValidationDto> {
  try {
    const { data } = await apolloClient.query({
      query: VALIDATE_IPG_LDM_STC_PART_MEMBERS,
      variables: { members },
      fetchPolicy: 'network-only'
    });
    return data.validateIpgLdMStcPartMembers as IpgLdMStcPartValidationDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Удалить профиль.
 */
export async function deleteIpgLdMStcPart(id: number): Promise<boolean> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: DELETE_IPG_LDM_STC_PART,
      variables: { id }
    });
    return Boolean(data?.deleteIpgLdMStcPart);
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Боевая cost-net как у {@code _2606}.
 */
export async function fetchMonfCostNet(): Promise<MonfCostNetDto> {
  try {
    const { data } = await apolloClient.query({
      query: MONF_COST_NET,
      fetchPolicy: 'network-only'
    });
    return data.monfCostNet as MonfCostNetDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Узлы stCost для выбора состава фильтра.
 */
export async function fetchMonfLoadableStCosts(
  stNetKey?: number | null
): Promise<MonfLoadableStcNodeDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: MONF_LOADABLE_STC_COSTS,
      variables: { stNetKey: stNetKey ?? null },
      fetchPolicy: 'network-only'
    });
    return (data?.monfLoadableStCosts ?? []) as MonfLoadableStcNodeDto[];
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Сериализовать ключи в `CUSTOM:…` (или ALL при пустом). Устарело: сессия хранит PART:id.
 */
export function serializePartStcFilter(stcKeys: number[]): string {
  const unique = [...new Set(stcKeys.filter((k) => k > 0))].sort((a, b) => a - b);
  if (unique.length === 0) {
    return 'ALL';
  }
  return `CUSTOM:${unique.join(',')}`;
}

/**
 * Разобрать `CUSTOM:195,172` → ключи.
 */
export function parseCustomStcFilter(raw: string | null | undefined): number[] {
  if (raw == null || !raw.startsWith('CUSTOM:')) {
    return [];
  }
  return raw
    .slice('CUSTOM:'.length)
    .split(',')
    .map((s) => Number(s.trim()))
    .filter((n) => Number.isFinite(n) && n > 0);
}

/**
 * Ссылка сессии на именованный профиль.
 */
export function serializePartRef(partId: number): string {
  return `PART:${partId}`;
}
