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

<!-- The content types the search is limited to -->
<template>
  <div class="mb-4">
    <setting-radios
      :label="$t('searchField.settings.types')"
      :value="selected ? 'selected' : 'all'"
      :options="choices"
      class="mb-2"
      @input="$emit('update:selected', $event === 'selected')" />
    <fieldset
      v-if="selected"
      ref="types"
      :aria-label="$t('searchField.settings.types')"
      class="no-border ma-0 pa-0">
      <v-tooltip
        v-for="type in options"
        :key="type.name"
        :disabled="!notInSpaces(type)"
        bottom>
        <template #activator="{ on, attrs }">
          <div v-bind="attrs" v-on="on">
            <v-checkbox
              :input-value="types.includes(type.name)"
              :disabled="notInSpaces(type)"
              class="ma-0 pa-0"
              hide-details
              dense
              @change="toggle(type.name, $event)">
              <template #label>
                <span class="text-body">{{ type.label }}</span>
              </template>
            </v-checkbox>
          </div>
        </template>
        <span>{{ $t('searchField.settings.types.notInSpaces') }}</span>
      </v-tooltip>
    </fieldset>
    <div v-if="ignoredTypes" class="text-subtitle text-start mt-2">
      {{ $t('searchField.settings.types.ignored', {0: ignoredTypes}) }}
    </div>
  </div>
</template>
<script>
import {getTypeLabel} from '../../searchField.js';

export default {
  props: {
    // Whether the search is limited to some types
    selected: {
      type: Boolean,
      default: false,
    },
    // Names of the selected types
    types: {
      type: Array,
      default: () => [],
    },
    // Whether the search is limited to some spaces
    inSpaces: {
      type: Boolean,
      default: false,
    },
  },
  computed: {
    choices() {
      return ['all', 'selected'].map(value => ({
        value,
        label: this.$t(`searchField.settings.types.${value}`),
      }));
    },
    options() {
      return this.$root.connectors
        .map(({name, spaceFilterEnabled}) => ({
          name,
          spaceFilterEnabled,
          label: getTypeLabel(name, key => this.$t(key)),
        }))
        .sort((type1, type2) => type1.label.localeCompare(type2.label));
    },
    // The search drawer searches these types only when no space is selected
    ignoredTypes() {
      return this.inSpaces && this.options
        .filter(({name, spaceFilterEnabled}) => !spaceFilterEnabled && (!this.selected || this.types.includes(name)))
        .map(({label}) => label)
        .join(', ');
    },
  },
  methods: {
    // A checked type stays enabled, so that it can be unchecked
    notInSpaces(type) {
      return this.inSpaces && !type.spaceFilterEnabled && !this.types.includes(type.name);
    },
    toggle(name, checked) {
      const types = this.types.filter(type => type !== name);
      this.$emit('update:types', checked ? [...types, name] : types);
      // The browser restores the native state once the click is over, which a screen reader announces
      window.setTimeout(() => this.$refs.types?.querySelectorAll('input[type="checkbox"]')
        .forEach((input, index) => input.checked = this.types.includes(this.options[index]?.name)));
    },
  },
};
</script>
