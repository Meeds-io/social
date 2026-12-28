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
  <v-card
    v-if="suggestions.length"
    class="section-anchor-suggestions border-color mt-1 mb-4"
    flat>
    <div :id="titleId" class="text-subtitle px-3 pt-2">
      {{ $t('sectionAnchorSuggestions.title') }}
    </div>
    <v-list
      :aria-labelledby="titleId"
      class="py-1"
      dense>
      <v-list-item
        v-for="anchor in suggestions"
        :key="anchor"
        class="px-3"
        @click="$emit('select', anchor)">
        <v-list-item-title class="text-body">{{ anchor }}</v-list-item-title>
      </v-list-item>
    </v-list>
  </v-card>
</template>
<script>
// Placed under a link field: once '#' is typed, it suggests the anchors of the sections of the page the field is edited
// from, those not saved yet included
export default {
  props: {
    // The link typed in the field
    value: {
      type: String,
      default: null,
    },
  },
  data: () => ({
    titleId: `sectionAnchorSuggestions${parseInt(Math.random() * 65536)}`,
  }),
  computed: {
    suggestions() {
      const link = this.value?.trim?.()?.toLowerCase?.();
      if (!link?.startsWith?.('#')) {
        return [];
      }
      const anchors = [...document.querySelectorAll('.layout-section[data-anchor]')]
        .map(section => `#${section.dataset.anchor}`);
      return anchors.some(anchor => anchor.toLowerCase() === link)
        ? []
        : [...new Set(anchors)].filter(anchor => anchor.toLowerCase().startsWith(link));
    },
  },
};
</script>
