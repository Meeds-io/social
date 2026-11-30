<!--
  This file is part of the Meeds project (https://meeds.io/).

  Copyright (C) 2026 Meeds Association contact@meeds.io

  This program is free software; you can redistribute it and/or
  modify it under the terms of the GNU Lesser General Public
  License as published by the Free Software Foundation; either
  version 3 of the License, or (at your option) any later version.

  This program is distributed in the hope that it will be useful,
  but WITHOUT ANY WARRANTY; without even the implied warranty of
  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
  Lesser General Public License for more details.

  You should have received a copy of the GNU Lesser General Public License
  along with this program; if not, write to the Free Software Foundation,
  Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
-->
<template>
  <div
    v-if="items.length"
    class="search-field-matches d-flex flex-row flex-nowrap align-center overflow-hidden pt-1 text-body-2 text-color">
    <v-icon
      :title="fieldMatches.tooltip"
      size="14"
      class="icon-default-color flex-shrink-0 me-2">
      {{ fieldMatches.icon }}
    </v-icon>
    <span
      v-for="(item, index) in items"
      :key="index"
      class="search-field-match text-truncate">
      <span v-if="index" class="mx-1">·</span>{{ item.label }}: <span v-sanitized-html="item.valueHtml"></span>
    </span>
    <v-chip
      v-if="fieldMatches.more > 0"
      class="search-field-more flex-shrink-0 ms-2"
      x-small
      outlined>
      {{ fieldMatches.moreLabel }}
    </v-chip>
  </div>
</template>
<script>
/**
 * The line a unified-search card shows under its excerpt when the result
 * matched in a contributor's data (a form value, for instance): the
 * contributor's icon with its tooltip, the matched « label: value » items as
 * the contributor gives them (at most a few), and a chip counting the others.
 * Every text arrives localized from the server; each value is HTML whose only
 * tags are <mark>, sanitized again here. Renders nothing without items.
 */
export default {
  props: {
    fieldMatches: {
      type: Object,
      default: null,
    },
  },
  computed: {
    /**
     * The matched items to show, as the contributor gave them.
     *
     * @returns {Array} the items, empty for none
     */
    items() {
      return this.fieldMatches?.items || [];
    },
  },
};
</script>
