package com.dsh.wxantirevoke;

import android.app.Application;
import android.content.Context;

/**
 * 应用入口：启动时确保配置镜像所需的权限，并发布一次配置。
 */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ConfigPublisher.ensurePermission(this);
        // 后台准备铃声副本/登记内部媒体库，完成后自动重建渠道并发布配置
        SysTone.prepare(this);
        ConfigPublisher.publish(this);
    }
}
