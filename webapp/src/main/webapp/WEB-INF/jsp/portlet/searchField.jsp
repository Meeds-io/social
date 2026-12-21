<%@ page import="org.apache.commons.text.StringEscapeUtils" %>
<%@ page import="io.meeds.social.portlet.SearchFieldPortlet" %>
<%@ taglib uri="http://java.sun.com/portlet_2_0" prefix="portlet" %>
<portlet:defineObjects />
<portlet:actionURL var="saveSettingsUrl" />
<portlet:resourceURL var="settingsUrl" />
<%!
  private static String scriptString(Object value) {
    return value == null ? "null" : "'" + StringEscapeUtils.escapeEcmaScript(String.valueOf(value)).replace("<", "\\u003c") + "'";
  }
%>
<%
  String appId = "searchField" + renderRequest.getWindowID();
  boolean canEdit = Boolean.TRUE.equals(request.getAttribute("canEdit"));
  String settings = SearchFieldPortlet.getSettingsJson(renderRequest.getPreferences(),
                                                       (String) request.getAttribute("settingName"),
                                                       request.getRemoteUser(),
                                                       canEdit);
  boolean hidden = Boolean.TRUE.equals(request.getAttribute("hidden"));
  if (SearchFieldPortlet.isShownTo(renderRequest.getPreferences(), request.getRemoteUser(), canEdit)) {
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application v-application--is-ltr theme--light"
    id="<%=appId%>">
    <script type="text/javascript">
      require(['PORTLET/social/SearchField'], app => app.init(<%=scriptString(appId)%>, {
        ...JSON.parse(<%=scriptString(settings)%>),
        connectors: JSON.parse(<%=scriptString(request.getAttribute("connectors"))%>),
        canEdit: <%=canEdit%>,
        hidden: <%=hidden%>,
        saveSettingsUrl: <%=scriptString(saveSettingsUrl)%>,
        settingsUrl: <%=scriptString(settingsUrl)%>,
      }));
    </script>
  </div>
</div>
<% } %>
