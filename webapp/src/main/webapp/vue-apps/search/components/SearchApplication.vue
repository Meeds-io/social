<template>
  <v-app role="search">
    <v-btn
      v-if="!$root.buttonHidden"
      :title="tooltip"
      :aria-label="tooltip"
      icon
      class="transparent"
      @click="$refs.drawer.toogle()">
      <v-icon size="20">fa-search</v-icon>
    </v-btn>
    <search-drawer
      ref="drawer"
      :connectors="connectors"
      :request="$root.request"
      :skin-urls="skinUrls" />
  </v-app>
</template>
<script>
export default {
  props: {
    connectors: {
      type: Array,
      default: () => [],
    },
    skinUrls: {
      type: Array,
      default: () => [],
    },
  },
  computed: {
    tooltip() {
      return `${this.$t('Search.button.tooltip')} ${this.$t('Search.button.tooltip.shortcut')}`;
    },
  },
  created() {
    document.addEventListener('search-request', this.openRequest);
  },
  beforeDestroy() {
    document.removeEventListener('search-request', this.openRequest);
  },
  methods: {
    openRequest(event) {
      this.$refs.drawer.openRequest(event.detail);
    },
  },
};
</script>
