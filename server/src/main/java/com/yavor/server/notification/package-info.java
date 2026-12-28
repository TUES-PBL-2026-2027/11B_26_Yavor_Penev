@ApplicationModule(allowedDependencies = {"auth::api", "auth::events", "team::api", "team::events", "task::api", "task::events"})
package com.yavor.server.notification;

import org.springframework.modulith.ApplicationModule;
