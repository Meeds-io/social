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

<!-- The search field: the magnifier, the input and the icon telling that the search is prefiltered -->
<template>
  <!-- The card gives its own corners to its first child -->
  <div class="full-width">
    <v-sheet
      class="translucent-background focus-ring-within border-box-sizing d-flex align-center mx-auto px-5"
      tag="form"
      role="search"
      rounded="pill"
      elevation="4"
      max-width="860"
      height="48"
      @submit.prevent="search">
      <v-btn
        :title="$t('searchField.search')"
        :aria-label="$t('searchField.search')"
        :disabled="preview"
        :loading="loading"
        class="focus-overlay-on-keyboard flex-shrink-0 ms-n1"
        type="submit"
        small
        icon>
        <v-icon size="18">fa-search</v-icon>
      </v-btn>
      <input
        ref="input"
        v-model="term"
        :placeholder="placeholder"
        :aria-label="placeholder"
        :disabled="preview"
        :class="preview && 'not-clickable'"
        class="ignore-vuetify-classes no-border no-box-shadow transparent min-width-0 fill-height text-overflow-ellipsis text-body flex-grow-1 my-0 mx-2 pa-0"
        enterkeyhint="search"
        autocomplete="off"
        type="text">
      <v-btn
        v-if="term"
        :title="$t('searchField.clear')"
        :aria-label="$t('searchField.clear')"
        class="search-field-clear flex-shrink-0 me-1"
        small
        icon
        @click="clear">
        <v-icon size="16">fa-times</v-icon>
      </v-btn>
      <div v-if="filtersTitle" class="d-flex align-self-stretch py-3">
        <v-divider vertical />
      </div>
      <v-tooltip
        v-if="filtersTitle"
        bottom>
        <template #activator="{on}">
          <button
            :aria-label="filtersTitle"
            type="button"
            class="search-field-filter-icon not-clickable d-flex align-center flex-shrink-0 ps-3"
            v-on="on">
            <v-icon size="16" class="primary--text">fa-filter</v-icon>
          </button>
        </template>
        <span>{{ filtersTitle }}</span>
      </v-tooltip>
    </v-sheet>
  </div>
</template>
<script>
export default {
  props: {
    placeholder: {
      type: String,
      default: null,
    },
    // Text of the filter icon, which shows only with it
    filtersTitle: {
      type: String,
      default: null,
    },
    loading: {
      type: Boolean,
      default: false,
    },
    // Shows the field without letting it search
    preview: {
      type: Boolean,
      default: false,
    },
  },
  data: () => ({
    term: '',
  }),
  methods: {
    clear() {
      this.term = '';
      this.$refs.input.focus();
    },
    search() {
      const term = this.term.trim();
      if (term) {
        this.$emit('search', term);
      } else {
        this.$refs.input.focus();
      }
    },
  },
};
</script>
