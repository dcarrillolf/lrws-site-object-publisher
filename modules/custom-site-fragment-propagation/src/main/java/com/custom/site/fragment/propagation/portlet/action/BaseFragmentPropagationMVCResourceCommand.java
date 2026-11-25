package com.custom.site.fragment.propagation.portlet.action;

import com.custom.site.fragment.propagation.security.permission.FragmentPropagationPermission;
import com.custom.site.fragment.propagation.service.FragmentPropagationService;

import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.portlet.bridges.mvc.BaseMVCResourceCommand;
import com.liferay.portal.kernel.security.auth.AuthTokenUtil;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ContentTypes;
import com.liferay.portal.kernel.util.ParamUtil;
import com.liferay.portal.kernel.util.PortalUtil;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.util.WebKeys;

import jakarta.portlet.ResourceRequest;
import jakarta.portlet.ResourceResponse;

import jakarta.servlet.http.HttpServletRequest;

import java.io.PrintWriter;

import java.util.Objects;

/**
 * Common handling of the operations of the portlet: every operation works on
 * the current site, checks FragmentPropagationPermission and answers JSON.
 * Write operations must also be POST requests with the session authentication
 * token (CSRF), like portlet actions.
 *
 * @author Custom
 */
public abstract class BaseFragmentPropagationMVCResourceCommand
	extends BaseMVCResourceCommand {

	@Override
	protected void doServeResource(
			ResourceRequest resourceRequest, ResourceResponse resourceResponse)
		throws Exception {

		ThemeDisplay themeDisplay = (ThemeDisplay)resourceRequest.getAttribute(
			WebKeys.THEME_DISPLAY);

		int status = 200;
		Object result;

		try {
			Group group = themeDisplay.getScopeGroup();

			FragmentPropagationPermission.check(
				themeDisplay.getPermissionChecker(), group);

			if (isWrite()) {
				_checkWriteRequest(resourceRequest);
			}

			result = getResult(
				resourceRequest, themeDisplay, group.getGroupId());
		}
		catch (PrincipalException principalException) {
			if (_log.isDebugEnabled()) {
				_log.debug(principalException);
			}

			status = 403;
			result = _error(principalException.getMessage());
		}
		catch (FragmentPropagationService.ConflictException
					conflictException) {

			status = 409;
			result = _error(conflictException.getMessage());
		}
		catch (PortalException portalException) {
			if (_log.isDebugEnabled()) {
				_log.debug(portalException);
			}

			status = 400;
			result = _error(portalException.getMessage());
		}
		catch (Exception exception) {
			_log.error(exception);

			status = 500;
			result = _error(String.valueOf(exception.getMessage()));
		}

		resourceResponse.setContentType(ContentTypes.APPLICATION_JSON);
		resourceResponse.setStatus(status);

		PrintWriter printWriter = resourceResponse.getWriter();

		printWriter.write(String.valueOf(result));
	}

	/**
	 * Returns the JSON of the operation for the site groupId. The permission
	 * check is already done.
	 */
	protected abstract Object getResult(
			ResourceRequest resourceRequest, ThemeDisplay themeDisplay,
			long groupId)
		throws PortalException;

	/**
	 * Returns true for the operations that change data (POST + CSRF token).
	 */
	protected boolean isWrite() {
		return false;
	}

	protected JSONObject ok() {
		return JSONUtil.put("ok", true);
	}

	private void _checkWriteRequest(ResourceRequest resourceRequest)
		throws PrincipalException {

		if (!Objects.equals(resourceRequest.getMethod(), "POST")) {
			throw new PrincipalException("This operation requires POST");
		}

		HttpServletRequest httpServletRequest =
			PortalUtil.getOriginalServletRequest(
				PortalUtil.getHttpServletRequest(resourceRequest));

		String token = httpServletRequest.getHeader("X-CSRF-Token");

		if (Validator.isNull(token)) {
			token = ParamUtil.getString(httpServletRequest, "p_auth");
		}

		if (Validator.isNull(token) ||
			!Objects.equals(token, AuthTokenUtil.getToken(httpServletRequest))) {

			throw new PrincipalException("Invalid authentication token");
		}
	}

	private JSONObject _error(String message) {
		return JSONUtil.put("error", message);
	}

	private static final Log _log = LogFactoryUtil.getLog(
		BaseFragmentPropagationMVCResourceCommand.class);

}
