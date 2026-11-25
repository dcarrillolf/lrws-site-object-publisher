package com.custom.site.fragment.propagation.security.permission;

import com.liferay.portal.kernel.model.Group;
import com.liferay.portal.kernel.security.auth.PrincipalException;
import com.liferay.portal.kernel.security.permission.PermissionChecker;

/**
 * Único punto de control de permisos de la aplicación. Lo usan la entrada del
 * menú, la vista (view.jsp) y todas las operaciones (MVCResourceCommand).
 *
 * Para cambiar quién puede usar la aplicación, modifica solo el método
 * {@link #contains(PermissionChecker, Group)}.
 *
 * @author Custom
 */
public class FragmentPropagationPermission {

	public static void check(PermissionChecker permissionChecker, Group group)
		throws PrincipalException {

		if (!contains(permissionChecker, group)) {
			throw new PrincipalException(
				"Only instance or site administrators can use fragment " +
					"propagation");
		}
	}

	/**
	 * Por defecto: administrador de la instancia o administrador del sitio.
	 */
	public static boolean contains(
		PermissionChecker permissionChecker, Group group) {

		if ((permissionChecker == null) || !permissionChecker.isSignedIn() ||
			(group == null) ||
			(group.getCompanyId() != permissionChecker.getCompanyId())) {

			return false;
		}

		// Administrador de la instancia

		if (permissionChecker.isCompanyAdmin()) {
			return true;
		}

		// Administrador del sitio

		return permissionChecker.isGroupAdmin(group.getGroupId());
	}

}
