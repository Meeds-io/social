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

<!-- A line of a settings drawer: a label with its switch, or with the control given in the slot -->
<template>
  <!-- On a narrow screen, a wide control goes under its label; a switch stays beside it -->
  <div :class="$slots.default && 'flex-wrap'" class="d-flex align-center mb-4">
    <div class="flex-grow-1 flex-shrink-1 text-body text-start me-2">
      <div>{{ label }}</div>
      <div v-if="hint" class="text-subtitle">{{ hint }}</div>
    </div>
    <div v-if="$slots.default" class="d-flex align-center flex-grow-0 flex-shrink-0 ms-auto">
      <slot></slot>
    </div>
    <v-switch
      v-else
      ref="switch"
      :input-value="value"
      :disabled="disabled"
      :aria-label="label"
      class="my-0 me-n2 pt-0 flex-grow-0 flex-shrink-0"
      hide-details
      @change="$emit('input', !!$event)" />
  </div>
</template>
<script>
export default {
  props: {
    label: {
      type: String,
      default: null,
    },
    hint: {
      type: String,
      default: null,
    },
    // The state of the switch
    value: {
      type: Boolean,
      default: false,
    },
    disabled: {
      type: Boolean,
      default: false,
    },
  },
  watch: {
    // The browser restores the native state once the click is over, which a screen reader announces
    value() {
      window.setTimeout(() => {
        const input = this.$refs.switch?.$el.querySelector('input');
        if (input) {
          input.checked = this.value;
        }
      });
    },
  },
};
</script>
