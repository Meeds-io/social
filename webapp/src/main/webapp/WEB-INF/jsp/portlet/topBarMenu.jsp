<%@page import="java.util.Objects"%>
<%@page import="org.exoplatform.portal.application.PortalRequestContext"%>
<%@page import="org.exoplatform.web.PortalHttpServletResponseWrapper"%>
<%@page import="java.net.URLEncoder"%>
<%@page import="org.exoplatform.portal.mop.user.UserNode"%>
<%@page import="org.exoplatform.container.ExoContainerContext"%>
<%@page import="org.exoplatform.portal.config.UserPortalConfigService"%>
<%@page import="org.exoplatform.portal.mop.SiteKey"%>
<%@page import="org.exoplatform.portal.mop.SiteType"%>
<%@page import="org.exoplatform.portal.config.UserACL"%>
<%@page import="org.exoplatform.portal.config.model.PortalConfig"%>
<%@page import="org.exoplatform.portal.mop.service.LayoutService"%>
<%@page import="org.exoplatform.services.security.ConversationState"%>
<%@page import="javax.portlet.PortletPreferences"%>
<%@page import="org.json.JSONException"%>
<%@page import="org.json.JSONObject"%>
<%@page import="org.exoplatform.social.attachment.AttachmentService"%>
<%@page import="org.exoplatform.social.metadata.MetadataService"%>
<%@page import="org.exoplatform.social.metadata.model.MetadataItem"%>
<%@page import="io.meeds.social.core.plugin.TopBarMenuCardAttachmentPlugin"%>
<%@taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<%
  PortalRequestContext rcontext = PortalRequestContext.getCurrentInstance();
  UserPortalConfigService portalConfigService = ExoContainerContext.getService(UserPortalConfigService.class);
  SiteKey siteKey = rcontext.getSiteKey();

  UserNode userNode = portalConfigService.getSiteRootNode(siteKey.getTypeName(), siteKey.getName(), request.getRemoteUser(), true);
  String parentNodeId = userNode == null || userNode.getChildrenCount() == 0 || userNode.getChild(0).getChildrenCount() == 0 ? null : userNode.getChild(0).getId();
  // The language of the page, which the menu's labels are asked in
  String lang = rcontext.getLocale().toLanguageTag();
  if (parentNodeId != null) {
    PortalHttpServletResponseWrapper responseWrapper = (PortalHttpServletResponseWrapper) rcontext.getResponse();
    responseWrapper.addHeader("Link", "</portal/rest/v1/navigations/" + siteKey.getType().name() + "?siteName=" + URLEncoder.encode(siteKey.getName()) + "&scope=ALL&visibility=displayed&visibility=temporal&nodeId=" + parentNodeId + "&expand=true&lang=" + URLEncoder.encode(lang) + ">; rel=preload; as=fetch; crossorigin=use-credentials", false);
  }
  // The display options set in the site layout editor: only names and values made of letters, digits, '_' and '#'
  // reach the page, the menu checking each value against its options list
  String[] settingNames = { "selectedItemStyle", "selectedItemColor", "submenus", "openSubmenusOn",
                            "showIconsInTopBar", "showIconsInSubmenus", "showDescriptionsInSubmenus", "onScroll", "atTop", "mobile" };
  PortletPreferences preferences = renderRequest.getPreferences();
  StringBuilder settings = new StringBuilder();
  for (String settingName : settingNames) {
    String value = preferences.getValue(settingName, null);
    if (value != null && value.matches("^[A-Za-z0-9_#]{1,32}$")) {
      settings.append(settings.length() == 0 ? "" : ",").append(settingName).append(":'").append(value).append("'");
    }
  }
  // The columns of the submenus' groups, a JSON text holding page names: encoded, the menu decodes and checks it
  String submenuColumns = preferences.getValue("submenuColumns", null);
  if (submenuColumns != null && !submenuColumns.isEmpty()) {
    settings.append(settings.length() == 0 ? "" : ",")
            .append("submenuColumns:decodeURIComponent('")
            .append(URLEncoder.encode(submenuColumns, "UTF-8").replace("+", "%20"))
            .append("')");
  }
  // The cards at the end of the submenus, a JSON text holding what editors wrote: encoded as well, with the address of
  // each card's image. Only the columns show them, and visitors get the cards that are on; the drawer of the site layout
  // editor edits them all
  boolean isDraft = siteKey.getType() == SiteType.DRAFT;
  JSONObject submenuCards = new JSONObject();
  if (isDraft || "COLUMNS".equals(preferences.getValue("submenus", null))) {
    try {
      JSONObject storedCards = new JSONObject(preferences.getValue("submenuCards", "{}"));
      for (String pageName : storedCards.keySet()) {
        JSONObject card = storedCards.optJSONObject(pageName);
        if (card != null && (isDraft || card.optBoolean("show"))) {
          submenuCards.put(pageName, card);
        }
      }
    } catch (JSONException e) {
      // no card can be read from such a text
      submenuCards = new JSONObject();
    }
  }
  if (!submenuCards.isEmpty()) {
    settings.append(settings.length() == 0 ? "" : ",")
            .append("submenuCards:decodeURIComponent('")
            .append(URLEncoder.encode(submenuCards.toString(), "UTF-8").replace("+", "%20"))
            .append("')");
  }
  // the drawer lists every stored image, that of a page without a card included: publishing puts them all online
  if (isDraft || !submenuCards.isEmpty()) {
    String menuName = preferences.getValue("menuName", null);
    PortalConfig cardsSite = menuName == null || !menuName.matches("^[A-Za-z0-9_-]{1,64}$") ? null : ExoContainerContext.getService(LayoutService.class).getPortalConfig(siteKey);
    if (cardsSite != null) {
      String cardsPrefix = cardsSite.getId() + ":" + menuName + ":";
      JSONObject cardImages = new JSONObject();
      // the oldest first: of two images a card being changed holds, the last one, the new one, is kept
      for (MetadataItem image : ExoContainerContext.getService(MetadataService.class)
                                                   .getMetadataItemsByMetadataTypeAndObjectIdPrefix(AttachmentService.METADATA_TYPE.getName(),
                                                                                                    TopBarMenuCardAttachmentPlugin.OBJECT_TYPE,
                                                                                                    cardsPrefix)) {
        String pageName = image.getObjectId().substring(cardsPrefix.length());
        if (isDraft || submenuCards.has(pageName)) {
          cardImages.put(pageName, "/portal/rest/v1/social/attachments/" + TopBarMenuCardAttachmentPlugin.OBJECT_TYPE + "/"
              + URLEncoder.encode(image.getObjectId(), "UTF-8").replace("+", "%20") + "/" + image.getMetadata().getName());
        }
      }
      settings.append(settings.length() == 0 ? "" : ",")
              .append("cardImages:decodeURIComponent('")
              .append(URLEncoder.encode(cardImages.toString(), "UTF-8").replace("+", "%20"))
              .append("')");
    }
  }
  String settingsObject = "{" + settings + "}";
  // The settings are edited in the site layout editor only, which renders the menu in the user's draft of the site:
  // a change reaches the site when the draft is published
  boolean canEdit = false;
  if (siteKey.getType() == SiteType.DRAFT && ConversationState.getCurrent() != null) {
    PortalConfig portalConfig = ExoContainerContext.getService(LayoutService.class).getPortalConfig(siteKey);
    canEdit = portalConfig != null
        && ExoContainerContext.getService(UserACL.class).hasEditPermission(portalConfig, ConversationState.getCurrent().getIdentity());
  }
  // The draft has no navigation of its own: the drawer lists the pages of the site it is a draft of
  SiteKey editedSiteKey = null;
  String editedParentNodeId = null;
  if (canEdit) {
    LayoutService layoutService = ExoContainerContext.getService(LayoutService.class);
    String editedSiteId = layoutService.getPortalConfig(siteKey).getProperty("draftOf");
    PortalConfig editedSite = editedSiteId != null && editedSiteId.matches("^[0-9]{1,18}$") ? layoutService.getPortalConfig(Long.parseLong(editedSiteId)) : null;
    // the property alone names no site: the user may edit the one it names
    if (editedSite != null
        && ExoContainerContext.getService(UserACL.class).hasEditPermission(editedSite, ConversationState.getCurrent().getIdentity())) {
      editedSiteKey = new SiteKey(editedSite.getType(), editedSite.getName());
      UserNode editedRootNode = portalConfigService.getSiteRootNode(editedSiteKey.getTypeName(), editedSiteKey.getName(), request.getRemoteUser(), true);
      editedParentNodeId = editedRootNode == null || editedRootNode.getChildrenCount() == 0 ? null : editedRootNode.getChild(0).getId();
    }
  }
  String portletStorageId = (String) request.getAttribute("portletStorageId");
  // A menu with no display option set keeps the cache id it had before the options existed
  String cacheId = "topBarMenu-" + (settings.length() == 0 ? Objects.hash(siteKey, parentNodeId, lang) : Objects.hash(siteKey, parentNodeId, lang, settingsObject));
%>
<div class="VuetifyApp">
  <div data-app="true" class="v-application v-application--is-ltr theme--light grey" id="topBarMenu">
    <%-- The script below:
      - applies the bar's options on scroll and at the top to its section before the page shows, as the menu applies them;
      - for a transparent bar, which lies over the first section, sets the bar section's height for the section after it to
        start that much higher, measured again after each layout of the bar's section, before it is painted.
      It holds no template literal, whose placeholders the JSP engine would evaluate as expressions. The layout editors run
      it again with its line breaks removed: it holds no line comment, which would then end the script, and every statement
      ends with a semicolon --%>
    <script type="text/javascript">
      if (!window.topBarMenuLoaded) {
        window.topBarMenuLoaded = true;
        const topBarMenuSettings = <%=settingsObject%>;
        const topBarMenuSection = document.querySelector('#topBarMenu')?.closest?.('.layout-banner-top-section');
        if (topBarMenuSection && ['SCROLLS_AWAY', 'STAYS_AT_TOP', 'FLOATS'].includes(topBarMenuSettings.onScroll)) {
          topBarMenuSection.classList.add('topbar-menu-' + topBarMenuSettings.onScroll.toLowerCase().replaceAll('_', '-'));
        }
        if (topBarMenuSection && topBarMenuSettings.atTop === 'TRANSPARENT') {
          topBarMenuSection.classList.add('topbar-menu-transparent');
        }
        window.topBarMenuHtml = sessionStorage.getItem('<%=cacheId%>');
        if (window.topBarMenuHtml) {
          document.querySelector('#topBarMenu').innerHTML = window.topBarMenuHtml;
        }
        if (topBarMenuSection && topBarMenuSettings.atTop === 'TRANSPARENT') {
          const refreshTopBarMenuSectionHeight = () => topBarMenuSection.style.setProperty('--topbarMenuSectionHeight', topBarMenuSection.offsetHeight + 'px');
          refreshTopBarMenuSectionHeight();
          if (window.ResizeObserver) {
            new ResizeObserver(refreshTopBarMenuSectionHeight).observe(topBarMenuSection);
          }
        }
        require(['PORTLET/social/TopBarMenu'], app => app.init('<%=cacheId%>', <%=parentNodeId%>, '<%=lang%>', topBarMenuSettings, {
          canEdit: <%=canEdit%>,
          portletStorageId: '<%=canEdit && portletStorageId != null && portletStorageId.matches("^[0-9]+$") ? portletStorageId : ""%>',
          siteType: '<%=canEdit ? siteKey.getTypeName() : ""%>',
          siteName: decodeURIComponent('<%=canEdit ? URLEncoder.encode(siteKey.getName(), "UTF-8").replace("+", "%20") : ""%>'),
          editedSite: {
            type: '<%=editedSiteKey == null ? "" : editedSiteKey.getType().name()%>',
            name: decodeURIComponent('<%=editedSiteKey == null ? "" : URLEncoder.encode(editedSiteKey.getName(), "UTF-8").replace("+", "%20")%>'),
            parentNodeId: <%=editedParentNodeId%>,
          },
        }));
      }
    </script>
  </div>
</div>