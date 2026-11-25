package com.custom.site.fragment.propagation.portlet.action;

import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationMVCCommandNames;
import com.custom.site.fragment.propagation.constants.SiteFragmentPropagationPortletKeys;
import com.custom.site.fragment.propagation.service.FragmentPropagationService;

import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.portlet.bridges.mvc.MVCResourceCommand;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ParamUtil;

import jakarta.portlet.ResourceRequest;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Custom
 */
@Component(
	property = {
		"jakarta.portlet.name=" + SiteFragmentPropagationPortletKeys.SITE_FRAGMENT_PROPAGATION,
		"mvc.command.name=" + SiteFragmentPropagationMVCCommandNames.DELETE_EXECUTION
	},
	service = MVCResourceCommand.class
)
public class DeleteExecutionMVCResourceCommand
	extends BaseFragmentPropagationMVCResourceCommand {

	@Override
	protected Object getResult(
			ResourceRequest resourceRequest, ThemeDisplay themeDisplay,
			long groupId)
		throws PortalException {

		_fragmentPropagationService.deleteExecution(
			groupId, ParamUtil.getLong(resourceRequest, "backgroundTaskId"),
			ParamUtil.getBoolean(resourceRequest, "force"));

		return ok();
	}

	@Override
	protected boolean isWrite() {
		return true;
	}

	@Reference
	private FragmentPropagationService _fragmentPropagationService;

}
