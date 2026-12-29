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

<!-- The spaces the search is limited to -->
<template>
  <div class="mb-4">
    <setting-radios
      :label="$t('searchField.settings.spaces')"
      :value="selected ? 'selected' : 'all'"
      :options="choices"
      class="search-field-spaces mb-2"
      @input="$emit('update:selected', $event === 'selected')" />
    <template v-if="selected">
      <exo-identity-suggester
        :value="spaces"
        :labels="suggesterLabels"
        :include-users="false"
        name="searchFieldSpaces"
        include-spaces
        multiple
        @input="$emit('update:spaces', $event || [])" />
      <div v-if="hiddenCount" class="d-flex align-center">
        <div class="text-subtitle text-start flex-grow-1">
          {{ $t('searchField.settings.hiddenSpaces', {0: hiddenCount}) }}
        </div>
        <v-btn
          class="search-field-remove-hidden-spaces text-none flex-shrink-0"
          color="primary"
          small
          text
          @click="$emit('remove-hidden')">
          {{ $t('searchField.settings.hiddenSpaces.remove') }}
        </v-btn>
      </div>
    </template>
  </div>
</template>
<script>
export default {
  props: {
    // Whether the search is limited to some spaces
    selected: {
      type: Boolean,
      default: false,
    },
    // The selected spaces, as the space picker gives them
    spaces: {
      type: Array,
      default: () => [],
    },
    // Number of selected spaces the editor isn't a member of
    hiddenCount: {
      type: Number,
      default: 0,
    },
  },
  computed: {
    choices() {
      return ['all', 'selected'].map(value => ({
        value,
        label: this.$t(`searchField.settings.spaces.${value}`),
      }));
    },
    suggesterLabels() {
      return {
        placeholder: this.$t('searchField.settings.spaces.placeholder'),
        noDataLabel: this.$t('searchField.settings.spaces.noData'),
      };
    },
  },
};
</script>
