package com.dy.colony.app.utils;

import android.app.Activity;
import android.content.Context;

import com.hjq.permissions.OnPermissionCallback;
import com.hjq.permissions.XXPermissions;
import com.hjq.permissions.permission.PermissionLists;
import com.hjq.permissions.permission.base.IPermission;

import java.util.ArrayList;
import java.util.List;

/**
 * 应用权限管理工具类（基于 XXPermissions 封装）
 * 集中管理 App 核心权限申请，解决特殊权限与普通权限同时请求导致的系统设置页面覆盖问题。
 */
public class PermissionUtils {

    private PermissionUtils() {
        throw new UnsupportedOperationException("u can't instantiate me...");
    }

    /**
     * 权限回调接口封装
     */
    public interface Callback {
        /**
         * 授权结果回调
         *
         * @param grantedPermissions 已授予的权限名称列表
         * @param all                是否全部授予
         */
        void onGranted(List<String> grantedPermissions, boolean all);

        /**
         * 拒绝授权回调
         *
         * @param deniedPermissions 被拒绝的权限名称列表
         * @param never             是否有被永久拒绝（不再询问）的权限
         */
        void onDenied(List<String> deniedPermissions, boolean never);
    }

    /**
     * 判断是否已授予指定权限列表
     */
    public static boolean isGranted(Context context, IPermission... permissions) {
        if (permissions == null || permissions.length == 0) {
            return true;
        }
        return XXPermissions.isGrantedPermissions(context, permissions);
    }

    /**
     * 申请 App 首次启动所需的核心权限（包含文件访问权限、悬浮窗权限、位置、相机、手机状态等）
     * XXPermissions 会自动进行串行链式引导，避免多系统设置页面堆叠。
     *
     * @param activity 当前 Activity
     * @param callback 授权结果回调
     */
    public static void requestAppInitPermissions(Activity activity, Callback callback) {
        List<IPermission> permissions = new ArrayList<>();
        permissions.add(PermissionLists.getManageExternalStoragePermission());
        // 暂不申请悬浮窗权限（显示在其他应用的上层）
        // permissions.add(PermissionLists.getSystemAlertWindowPermission());
        permissions.add(PermissionLists.getCameraPermission());
        permissions.add(PermissionLists.getAccessFineLocationPermission());
        permissions.add(PermissionLists.getAccessCoarseLocationPermission());
        permissions.add(PermissionLists.getReadPhoneStatePermission());

        requestPermissions(activity, callback, permissions);
    }

    /**
     * 通用动态权限申请
     *
     * @param activity    当前 Activity
     * @param callback    授权结果回调
     * @param permissions 需要申请的权限列表
     */
    public static void requestPermissions(Activity activity, Callback callback, List<IPermission> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            if (callback != null) {
                callback.onGranted(new ArrayList<>(), true);
            }
            return;
        }

        XXPermissions.with(activity)
                .permissions(permissions)
                .request(new OnPermissionCallback() {
                    @Override
                    public void onResult(List<IPermission> grantedList, List<IPermission> deniedList) {
                        List<String> grantedNames = new ArrayList<>();
                        for (IPermission permission : grantedList) {
                            grantedNames.add(permission.getPermissionName());
                        }

                        List<String> deniedNames = new ArrayList<>();
                        boolean never = false;
                        for (IPermission permission : deniedList) {
                            deniedNames.add(permission.getPermissionName());
                            if (XXPermissions.isDoNotAskAgainPermission(activity, permission)) {
                                never = true;
                            }
                        }

                        if (deniedList.isEmpty()) {
                            if (callback != null) {
                                callback.onGranted(grantedNames, true);
                            }
                        } else {
                            if (callback != null) {
                                callback.onDenied(deniedNames, never);
                            }
                        }
                    }
                });
    }
}
