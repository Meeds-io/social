/*
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */
const MAX_NAMES = 3;

/**
 * @param {object} settings {spaceIds, contentTypes}
 * @param {Array} spaces {id, displayName} of the selected spaces the user can see
 * @param {Array} connectors search connectors the user can search with
 * @param {boolean} limited whether the search is limited to spaces the user
 *          may see none of
 * @returns {object} {inSpaces, spaces, types}: whether the search is limited to
 *          spaces, the ones to name, and the connectors searched, none for all
 */
export function getFilters(settings, spaces, connectors, limited) {
  const inSpaces = !!limited || settings.spaceIds.length > 0;
  const types = connectors.filter(({name}) => settings.contentTypes.includes(name));
  // The search drawer leaves the other types out as soon as a space is selected
  const searchedTypes = types.filter(({spaceFilterEnabled}) => !inSpaces || spaceFilterEnabled);
  return {
    inSpaces,
    spaces,
    types: searchedTypes.length ? searchedTypes : types,
  };
}

/**
 * @param {object} filters as getFilters gives them
 * @param {object} context {language, translate, hasTranslation}
 * @returns {string} what the search covers, as the placeholder of the field
 */
export function getFiltersPlaceholder({inSpaces, spaces, types}, {language, translate, hasTranslation}) {
  const typeNames = types.map(({name}) => {
    const key = `searchField.placeholder.type.${name}`;
    return hasTranslation(key) ? translate(key) : getTypeLabel(name, translate);
  });
  const spaceNames = inSpaces && !spaces.length
    ? [translate('searchField.placeholder.unknownSpaces')]
    : spaces.map(({displayName}) => displayName);
  const params = {
    0: enumerate(typeNames, language, count => translate('searchField.placeholder.typesCount', {0: count})),
    1: enumerate(spaceNames, language, count => translate('searchField.placeholder.spacesCount', {0: count})),
  };
  if (inSpaces) {
    return translate(types.length ? 'searchField.placeholder.typesInSpaces' : 'searchField.placeholder.spaces', params);
  }
  return translate(types.length ? 'searchField.placeholder.types' : 'searchField.placeholder.all', params);
}

/**
 * @param {object} filters as getFilters gives them
 * @param {Function} translate gives the label of a key
 * @returns {string} the filters by name, empty when the search has none
 */
export function getFiltersTitle({inSpaces, spaces, types}, translate) {
  const spaceNames = spaces.map(({displayName}) => displayName).join(', ');
  const names = [
    inSpaces && (spaceNames || translate('searchField.filters.unknownSpaces')),
    types.map(({name}) => getTypeLabel(name, translate)).join(', '),
  ].filter(Boolean).join(' · ');
  return names && translate('searchField.filters.title', {0: names});
}

/**
 * @param {string} name name of a search connector
 * @param {Function} translate gives the label of a key
 * @returns {string} its label, the one of the search drawer
 */
export function getTypeLabel(name, translate) {
  return translate(`search.connector.label.${name}`);
}

function enumerate(names, language, count) {
  if (names.length > MAX_NAMES) {
    return count(names.length);
  }
  return new Intl.ListFormat(language.replace('_', '-'), {type: 'conjunction'}).format(names);
}
