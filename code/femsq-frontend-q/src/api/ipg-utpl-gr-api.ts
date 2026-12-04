/**
 * GraphQL API: группы планов UtPl (ipgUtPlGr / GrP), C2 §6.13.4.
 */

import { gql } from '@apollo/client/core';

import { apolloClient } from '@/plugins/apollo';
import type { IpgUtPlDto } from '@/api/ipg-utpl-api';
import { RequestError } from './http';

/** Член группы. */
export interface IpgUtPlGrMemberDto {
  id: number;
  groupKey: number;
  plKey: number;
  plan?: IpgUtPlDto | null;
}

/** Группа планов. */
export interface IpgUtPlGrDto {
  id: number;
  ipgKey: number;
  name: string;
  members: IpgUtPlGrMemberDto[];
}

const PLAN_FIELDS = `
  iuplKey
  iuplNm
  iuplDate
  iuplAg
  iuplIpg
  ogaCode
  agNm
`;

const GROUP_FIELDS = `
  id
  ipgKey
  name
  members {
    id
    groupKey
    plKey
    plan {
      ${PLAN_FIELDS}
    }
  }
`;

const IPG_UT_PL_GR_BY_IPG = gql`
  query IpgUtPlGrByIpg($ipgKey: Int!) {
    ipgUtPlGrByIpg(ipgKey: $ipgKey) {
      ${GROUP_FIELDS}
    }
  }
`;

const CREATE_IPG_UT_PL_GR = gql`
  mutation CreateIpgUtPlGr($input: CreateIpgUtPlGrInput!) {
    createIpgUtPlGr(input: $input) {
      ${GROUP_FIELDS}
    }
  }
`;

const UPDATE_IPG_UT_PL_GR = gql`
  mutation UpdateIpgUtPlGr($id: Int!, $input: UpdateIpgUtPlGrInput!) {
    updateIpgUtPlGr(id: $id, input: $input) {
      ${GROUP_FIELDS}
    }
  }
`;

const DELETE_IPG_UT_PL_GR = gql`
  mutation DeleteIpgUtPlGr($id: Int!) {
    deleteIpgUtPlGr(id: $id)
  }
`;

const ADD_IPG_UT_PL_GR_MEMBER = gql`
  mutation AddIpgUtPlGrMember($groupKey: Int!, $plKey: Int!) {
    addIpgUtPlGrMember(groupKey: $groupKey, plKey: $plKey) {
      id
      groupKey
      plKey
      plan {
        ${PLAN_FIELDS}
      }
    }
  }
`;

const REMOVE_IPG_UT_PL_GR_MEMBER = gql`
  mutation RemoveIpgUtPlGrMember($id: Int!) {
    removeIpgUtPlGrMember(id: $id)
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
 * Группы планов ИП.
 */
export async function fetchIpgUtPlGrByIpg(ipgKey: number): Promise<IpgUtPlGrDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IPG_UT_PL_GR_BY_IPG,
      variables: { ipgKey },
      fetchPolicy: 'network-only'
    });
    return (data?.ipgUtPlGrByIpg ?? []) as IpgUtPlGrDto[];
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Создать группу.
 */
export async function createIpgUtPlGr(ipgKey: number, name: string): Promise<IpgUtPlGrDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: CREATE_IPG_UT_PL_GR,
      variables: { input: { ipgKey, name } }
    });
    return data.createIpgUtPlGr as IpgUtPlGrDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Переименовать группу.
 */
export async function updateIpgUtPlGr(id: number, name: string): Promise<IpgUtPlGrDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: UPDATE_IPG_UT_PL_GR,
      variables: { id, input: { name } }
    });
    return data.updateIpgUtPlGr as IpgUtPlGrDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Удалить группу.
 */
export async function deleteIpgUtPlGr(id: number): Promise<boolean> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: DELETE_IPG_UT_PL_GR,
      variables: { id }
    });
    return Boolean(data?.deleteIpgUtPlGr);
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Добавить план в группу.
 */
export async function addIpgUtPlGrMember(
  groupKey: number,
  plKey: number
): Promise<IpgUtPlGrMemberDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: ADD_IPG_UT_PL_GR_MEMBER,
      variables: { groupKey, plKey }
    });
    return data.addIpgUtPlGrMember as IpgUtPlGrMemberDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Убрать план из группы.
 */
export async function removeIpgUtPlGrMember(id: number): Promise<boolean> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: REMOVE_IPG_UT_PL_GR_MEMBER,
      variables: { id }
    });
    return Boolean(data?.removeIpgUtPlGrMember);
  } catch (err) {
    throw toError(err);
  }
}
