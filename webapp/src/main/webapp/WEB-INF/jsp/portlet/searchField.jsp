<%@ page import="org.apache.commons.text.StringEscapeUtils" %>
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
%>
<div class="VuetifyApp">
  <div data-app="true"
    class="v-application v-application--is-ltr theme--light"
    id="<%=appId%>">
    <script type="text/javascript">
      require(['PORTLET/social/SearchField'], app => app.init(<%=scriptString(appId)%>, {
        ...JSON.parse(<%=scriptString(request.getAttribute("settings"))%>),
        connectors: JSON.parse(<%=scriptString(request.getAttribute("connectors"))%>),
        canEdit: <%=canEdit%>,
        saveSettingsUrl: <%=scriptString(saveSettingsUrl)%>,
        settingsUrl: <%=scriptString(settingsUrl)%>,
      }));
    </script>
  </div>
</div>
