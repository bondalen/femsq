/**
 * GraphQL API: алиасы филиалов LdM (ipgLdMOgAlias), C2 §6.9.3.
 */

import { gql } from '@apollo/client/core';

import { apolloClient } from '@/plugins/apollo';
import { RequestError } from './http';

/** Строка алиаса. */
export interface IpgLdMOgAliasDto {
  id: number;
  agKey: number;
  alias: string;
  ogKey: number;
  note?: string | null;
  created?: string | null;
}

/** Ввод создания. */
export interface CreateIpgLdMOgAliasInput {
  agKey: number;
  alias: string;
  ogKey: number;
  note?: string | null;
}

/** Ввод обновления. */
export interface UpdateIpgLdMOgAliasInput {
  alias: string;
  ogKey: number;
  note?: string | null;
}

const ALIAS_FIELDS = `
  id
  agKey
  alias
  ogKey
  note
  created
`;

const IPG_LDM_OG_ALIASES = gql`
  query IpgLdMOgAliases($agKey: Int!) {
    ipgLdMOgAliases(agKey: $agKey) {
      ${ALIAS_FIELDS}
    }
  }
`;

const CREATE_IPG_LDM_OG_ALIAS = gql`
  mutation CreateIpgLdMOgAlias($input: CreateIpgLdMOgAliasInput!) {
    createIpgLdMOgAlias(input: $input) {
      ${ALIAS_FIELDS}
    }
  }
`;

const UPDATE_IPG_LDM_OG_ALIAS = gql`
  mutation UpdateIpgLdMOgAlias($id: Int!, $input: UpdateIpgLdMOgAliasInput!) {
    updateIpgLdMOgAlias(id: $id, input: $input) {
      ${ALIAS_FIELDS}
    }
  }
`;

const DELETE_IPG_LDM_OG_ALIAS = gql`
  mutation DeleteIpgLdMOgAlias($id: Int!) {
    deleteIpgLdMOgAlias(id: $id)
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
 * Список алиасов зоны агента.
 */
export async function fetchIpgLdMOgAliases(agKey: number): Promise<IpgLdMOgAliasDto[]> {
  try {
    const { data } = await apolloClient.query({
      query: IPG_LDM_OG_ALIASES,
      variables: { agKey },
      fetchPolicy: 'network-only'
    });
    return (data?.ipgLdMOgAliases ?? []) as IpgLdMOgAliasDto[];
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Создать алиас.
 */
export async function createIpgLdMOgAlias(
  input: CreateIpgLdMOgAliasInput
): Promise<IpgLdMOgAliasDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: CREATE_IPG_LDM_OG_ALIAS,
      variables: { input }
    });
    return data.createIpgLdMOgAlias as IpgLdMOgAliasDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Обновить алиас.
 */
export async function updateIpgLdMOgAlias(
  id: number,
  input: UpdateIpgLdMOgAliasInput
): Promise<IpgLdMOgAliasDto> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: UPDATE_IPG_LDM_OG_ALIAS,
      variables: { id, input }
    });
    return data.updateIpgLdMOgAlias as IpgLdMOgAliasDto;
  } catch (err) {
    throw toError(err);
  }
}

/**
 * Удалить алиас.
 */
export async function deleteIpgLdMOgAlias(id: number): Promise<boolean> {
  try {
    const { data } = await apolloClient.mutate({
      mutation: DELETE_IPG_LDM_OG_ALIAS,
      variables: { id }
    });
    return Boolean(data?.deleteIpgLdMOgAlias);
  } catch (err) {
    throw toError(err);
  }
}
