<!--

 This file is part of the Meeds project (https://meeds.io/).

 Copyright (C) 2026 Meeds Association contact@meeds.io

 This program is free software; you can redistribute it and/or
 modify it under the terms of the GNU Lesser General Public
 License as published by the Free Software Foundation; either
 version 3 of the License, or (at your option) any later version.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 Lesser General Public License for more details.

 You should have received a copy of the GNU Lesser General Public License
 along with this program; if not, write to the Free Software Foundation,
 Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.

-->
<template>
  <!-- the group is named here: v-radio-group drops the attributes it is given -->
  <div
    :id="id"
    :aria-labelledby="`${id}Title`"
    role="group">
    <div :id="`${id}Title`" class="text-header mb-1">
      {{ title }}
    </div>
    <v-radio-group
      :value="value"
      class="ma-0 pa-0"
      hide-details
      row
      @change="change">
      <v-radio
        v-for="choice in choices"
        :key="choice.value"
        :value="choice.value"
        :class="`${id}-${choice.value}`"
        class="ma-0 me-4">
        <template #label>
          <span class="text-body">{{ choice.label }}</span>
        </template>
      </v-radio>
      <slot></slot>
    </v-radio-group>
  </div>
</template>
<script>
export default {
  props: {
    id: {
      type: String,
      required: true,
    },
    value: {
      type: String,
      default: null,
    },
    title: {
      type: String,
      default: null,
    },
    choices: {
      type: Array,
      default: () => [],
    },
  },
  methods: {
    // The radios' inputs keep the checked state they rendered with once clicked: it is set again when the click is
    // over, so a screen reader announces the new state
    change(value) {
      this.$emit('input', value);
      window.setTimeout(() => {
        this.$el.querySelectorAll('input[type="radio"]').forEach((input, index) => input.checked = this.choices[index]?.value === value);
      });
    },
  },
};
</script>
