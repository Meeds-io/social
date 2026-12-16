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

<!-- A choice of a settings drawer, as radio buttons under its label -->
<template>
  <div
    :aria-label="label"
    class="mb-4"
    role="group">
    <div v-if="!hideLabel" class="text-body text-start mb-2">{{ label }}</div>
    <v-radio-group
      :value="value"
      class="mt-0 pa-0"
      hide-details
      @change="update">
      <v-radio
        v-for="option in options"
        :key="option.value"
        :value="option.value"
        class="ma-0 pa-0">
        <template #label>
          <span class="text-body">{{ option.label }}</span>
        </template>
      </v-radio>
    </v-radio-group>
  </div>
</template>
<script>
export default {
  props: {
    label: {
      type: String,
      default: null,
    },
    // Keeps the label for screen readers only, when a title above already says it
    hideLabel: {
      type: Boolean,
      default: false,
    },
    value: {
      type: String,
      default: null,
    },
    // [{value, label}]
    options: {
      type: Array,
      default: () => [],
    },
  },
  methods: {
    update(value) {
      this.$emit('input', value);
      // The browser restores the native state once the click is over, which a screen reader announces
      window.setTimeout(() => this.$el.querySelectorAll('input[type="radio"]')
        .forEach((input, index) => input.checked = this.options[index]?.value === this.value));
    },
  },
};
</script>
