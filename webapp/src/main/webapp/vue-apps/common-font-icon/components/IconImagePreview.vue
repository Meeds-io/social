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
  <v-avatar
    :height="size + 4"
    :min-width="size"
    :width="size + 8"
    class="d-flex justify-center align-center"
    tile>
    <v-img
      v-if="imageUrl"
      :src="imageUrl"
      :max-height="size"
      :height="size"
      :max-width="size"
      contain
      eager />
    <v-icon
      v-else
      :size="size"
      class="icon-default-color">
      {{ icon }}
    </v-icon>
  </v-avatar>
</template>
<script>
/** What an icon and image input holds: the image, or the icon when there is none. */
export default {
  props: {
    icon: {
      type: String,
      default: null,
    },
    imageUrl: {
      type: String,
      default: null,
    },
    size: {
      type: Number,
      default: 34,
    },
  },
};
</script>
