# Property refresh and synchronization

WiFi Widget presents information from Android's Wi-Fi APIs alongside values obtained from internet services. The home screen and launcher widget share the same property-resolution and remote-data infrastructure, but use different mechanisms to keep their displays up to date.

This document explains those mechanisms, the consistency rules for remote data, and the limitations imposed by Android. It describes the current implementation, **not a guarantee of when Android will execute background work**.

## Core concepts

| Operation          | Meaning                                                                                                                                    |
|--------------------|--------------------------------------------------------------------------------------------------------------------------------------------|
| **Rendering**      | Builds a presentation from current platform information and applicable cached remote values. It does not perform HTTP requests.            |
| **Refreshing**     | Attempts to retrieve enabled internet-derived data. It may subsequently cause a render, but a render does not necessarily imply a refresh. |
| **Reconciliation** | Re-evaluates cached data against the current network and configuration. It may change what can be displayed without making a request.      |
| **Recovery**       | Attempts to initialize remote-data groups that are still considered incomplete for the current network and configuration.                  |

The app has two categories of property input:

| Data                                                                                                | Source                                            | Lifetime                                                         |
|-----------------------------------------------------------------------------------------------------|---------------------------------------------------|------------------------------------------------------------------|
| Wi-Fi status and local properties, including SSID, link speed, DNS, gateway, and local IP addresses | Android's `WifiManager` and `ConnectivityManager` | Read from a platform snapshot for each property-resolution pass. |
| Public IPv4/IPv6, IP-based location, ISP, and ASN                                                   | `ipify` and `ip-api.com`                          | Held in network-scoped, **in-memory** repository caches.         |

`WidgetConfig` is persisted with DataStore. It defines enabled properties, order, property settings, appearance, and the widget's periodic refresh policy. **Resolved property values are not persisted.** User-assigned access point names, their BSSIDs, and optional SSID metadata are persisted as part of the widget configuration rather than as a history of observed property values. A new app process therefore starts without previously fetched remote values, even when a widget is already installed; subsequent observations, widget callbacks, or work may fetch them again.

## Architecture overview

The home screen reacts within its ViewModel lifetime. The widget can receive updates while the app process is running, but delegates HTTP to WorkManager so it does not depend on a network callback remaining active indefinitely. Both paths use `RemoteNetworkDataRepositoryImpl` and the same property-resolution logic.

```mermaid
flowchart TB
    Events[Wi-Fi, default-route, and configuration changes]

    subgraph Foreground[Foreground home screen]
        Sync[RemoteDataSynchronizer]
        Home[WifiStateProviderImpl]
    end

    subgraph Widget[Launcher widget]
        Observer[RemoteDataWidgetObserver]
        Work[WorkManager / WifiWidgetRefreshWorker]
        Provider[WifiWidgetProvider]
        Render[WidgetRenderCoordinator / WifiGlanceWidget]
        State[WidgetPresentationStateProvider]
    end

    Repo[RemoteNetworkDataRepositoryImpl]
    Properties[Property resolution and presentation]

    Events --> Sync
    Events --> Observer
    Sync -->|reconcile and foreground HTTP| Repo
    Sync -->|reconciled display inputs| Home
    Repo -->|published remote data| Home
    Repo -->|published remote data| Observer
    Observer -->|schedule recovery| Work
    Observer -->|request render| Render
    Work -->|widget HTTP| Repo
    Work -->|request render| Render
    Provider -->|widget updates and recovery| Work
    Provider -->|Glance update| Render
    Render -->|prepare snapshot| State
    State -->|widget-safe snapshot| Repo
    Home --> Properties
    State --> Properties
```

The diagram highlights the main data and control paths rather than every Android callback. A widget render can update local property rows without fetching remote data. Remote-data publication can independently initiate a new widget render.

### Component responsibilities

| Area                     | Main components                                                                  | Responsibility                                                                                |
|--------------------------|----------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------|
| Configuration            | `WidgetConfigScreenViewModel`, `WidgetConfigDataSourceImpl`, `WidgetManagerImpl` | Persist configuration, then apply widget scheduling and rendering side effects.               |
| Platform observations    | `WifiStatusSourceImpl`                                                           | Expose Wi-Fi status and default-egress observations, plus one-time status snapshots.          |
| Foreground orchestration | `RemoteDataSynchronizer`, `WifiStateProviderImpl`                                | Reconcile display inputs and manage foreground HTTP independently.                           |
| Widget observation       | `RemoteDataWidgetObserver`                                                       | React to network and published-data changes while the process is alive.                       |
| Background work          | `WifiWidgetWorkScheduler`, `WifiWidgetRefreshWorker`                             | Schedule and execute immediate, periodic, and recovery refreshes.                             |
| Shared data              | `RemoteNetworkDataRepositoryImpl`                                                | Plan HTTP requests, validate their network context, maintain caches, and publish remote data. |
| Property presentation    | `WifiPropertyResolverImpl`, `WifiPropertyPresentationProvider`                   | Resolve local and remote values and turn them into ordered display rows.                      |
| Widget presentation      | `WifiWidgetProvider`, `WidgetRenderCoordinator`, `WidgetPresentationStateProvider`, `WifiGlanceWidget` | Handle lifecycle events, request Glance updates, and render a coherent presentation snapshot. |

## Foreground home screen

### Observing changes and fetching data

`WifiStatusSourceImpl` exposes cold flows for Wi-Fi status and default-egress changes. Collection registers the relevant Android callbacks; stopping collection releases them. Default egress is observed separately because a VPN or another default route can change while the Wi-Fi connection remains the same.

`RemoteDataSynchronizer` runs for a home ViewModel lifetime. Its event handling follows this sequence:

1. Reconcile the repository against the current remote-data requirements and default route.
2. Publish reconciled Wi-Fi status and configuration inputs for presentation.
3. When warranted, launch or replace a separate HTTP refresh job.

Keeping HTTP in a separate, cancellable job prevents slow requests from blocking later reconciliation. A changed connected status, a default-egress event, or a relevant configuration change can initiate a refresh. Repeated observations with an unchanged Wi-Fi status can still recompute local properties **without repeating HTTP solely because of the duplicate status**. Disconnecting cancels the outstanding foreground refresh job.

The initial status observation owns the full startup refresh, even with a partially populated cache. `recoverOnResume()` defers retrieval until that observation establishes status, so startup behavior does not depend on resume ordering. After initialization, resume validates the current route and requirements and either shares the applicable active refresh or fetches only missing data. Connection, Wi-Fi identity, and default-egress events request full refreshes; remote-configuration changes request missing-data recovery, retaining applicable values and fetching only unsatisfied groups.

Resume and synchronization events share one refresh ownership decision. An active request is reusable only when its Wi-Fi identity, status, remote requirements, default-network identity, default-route usability, and direct-Wi-Fi/VPN classification match. Full retrievals satisfy either full or missing-data requests; missing-data retrievals satisfy only missing-data requests. Equivalent overlapping status and egress events therefore share HTTP, while every event still reconciles the cache and publishes inputs. Context changes cancel obsolete requests, and a full request replaces an active missing-data request. Completed or cancelled jobs are never reused as active requests: independent full-refresh events still retrieve again. There is no cooldown, debounce, separate resume history, or additional coordination mechanism. Failures and cancellation leave missing data recoverable on a later resume; disconnection cancels the job and clears its ownership metadata. HTTP never holds the ownership mutex or blocks reconciled input publication.

The foreground repository refresh validates the current default HTTP route. Unlike widget-specific refreshes, it does not require the widget's stricter route-eligibility policy.

### Building home-screen state

`WifiStateProviderImpl` combines the synchronizer's reconciled inputs with property configuration, the repository's published remote-data `StateFlow`, and location-access changes. It waits for the relevant remote configuration to be reconciled before displaying the new requirements, avoiding a transient mixture of new settings and old remote data.

`WifiPropertyResolverImpl` collects connection information, DHCP information, and the selected Wi-Fi link's properties once for each resolution pass. `WifiPropertyPresentationProvider` converts the resolved values into rows in the configured order. Properties without a usable value are normally omitted; the home screen does not use the widget's Battery Saver placeholder policy.

## Launcher widget

### Live observations while the process runs

`Application.onCreate()` initializes `RemoteDataWidgetObserver`, including its subscription to published remote-data changes. Its Wi-Fi and default-route callbacks run only while at least one widget is installed: the first widget starts observation, and removal of the last stops it.

A changed Wi-Fi connection or default route may cause a render, reconciliation, and scheduling of recovery if remote data is incomplete and widget HTTP is eligible. These callbacks **do not perform HTTP**. A change in published remote data can also request a render independently of the component that fetched it.

Changes in access point association or Wi-Fi identifier availability can independently trigger local widget rendering, even when the Wi-Fi network identity and connection status remain unchanged. Such changes do not themselves schedule remote data retrieval.

This fast path exists only while the app process is alive. Android may terminate that process; a network change alone cannot be relied upon to restart it.

### Other update entry points

| Trigger                        | Behavior                                                                                                                                                              |
|--------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Widget refresh button          | `RefreshWidgetAction` calls `WidgetManager.refresh()`: request a render immediately, then enqueue immediate WorkManager work. |
| Applied configuration          | Persist first, request a render, update periodic scheduling if refresh settings changed, and schedule existing recovery work when remote-data requirements changed, widgets are installed, and remote requirements remain enabled. |
| Periodic interval              | WorkManager schedules a new opportunity to refresh; it is not an exact timer.                                                                                         |
| Android widget update callback | Invalidate presentation, delegate to Glance, then reconcile and schedule eligible recovery. |
| Published remote-data change   | The application-scoped observer requests a widget render while widgets are installed.                                                                                 |

`onUpdate()` may be called when a widget is added, after a reboot, or upon restoration. **An app process restart alone does not invoke `onUpdate()`.** The application-scoped observer checks for incomplete remote data at startup when widgets are installed. Recovery uses unique WorkManager work with `KEEP`, so a concurrent provider update does not start a second recovery worker.

Android's `updatePeriodMillis` is set to `0`: periodic refreshes use WorkManager, not the platform widget-update timer.

### Location-access recovery

`WifiWidgetUI` installs `ObserveWidgetLocationAccessRecovery` for all three activity hosts. While a host is resumed, permission changes, location-services changes, and lifecycle resumes trigger fresh snapshots of Android permissions and system location services.
The process-wide `WidgetLocationRecoveryObserver` deduplicates observations across hosts and requests a local render when precise access becomes available, foreground access gains background access, or location services are re-enabled. Rendering requires both precise access and enabled services. The first sufficient observation also requests rendering. These transitions affect local Wi-Fi properties and never initiate remote refresh work; foreground and widget recovery independently own missing remote data.
Observation history stays in process memory, independently of Location Access screen scenarios and permission-flow state.

### Location access deterioration

Previously resolved SSID and BSSID values remain visible until the next
widget update, since losing location access does not invalidate them.
Access restoration and background permission upgrades proactively trigger
rendering to expose newly accessible values. This asymmetry is intentional.

### Scheduling and worker execution

`WifiWidgetWorkScheduler` manages three kinds of work:

| Work          | Scheduling                                                                                                           | Execution policy                                                                                                        |
|---------------|----------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|
| **Immediate** | Unique, replaceable one-time work; requests expedited execution with ordinary-work fallback if quota is unavailable. | When interactive, request rendering before route checks and HTTP, even though the caller also requested rendering. Persisted work can survive loss of the caller's pending dispatch. |
| **Periodic**  | Unique periodic work with an initial delay of one configured interval.                                               | When interactive, request an initial render before checking route eligibility or attempting HTTP. |
| **Recovery**  | Deduplicated one-time work with a connected-network constraint and exponential retry backoff.                        | Attempt only recovery-outstanding data; retry when eligibility or completion conditions are not met.                    |

WorkManager's [minimum periodic interval is 15 minutes](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work), but actual execution can be delayed by system scheduling and power-management policies. The recovery work's `CONNECTED` constraint does **not** prove that Wi-Fi is connected or that the default HTTP route is suitable; the worker and repository check those separately.

Configuration changes retain recovery's `KEEP` policy and exponential backoff. Pending work carries the recovery reason, not a configuration snapshot: each attempt reads current requirements, and the repository reads them again after acquiring its refresh mutex. Newly enabled requirements are therefore included when work executes; removed requirements are excluded from its fetch plan. Foreground configuration recovery invokes the repository directly and does not wait for WorkManager backoff. If the foreground satisfies the requirements first, pending widget recovery rechecks completeness and skips HTTP. Backoff can delay widget-only recovery but does not permanently omit new requirements.

`WifiWidgetRefreshWorker` also checks `PowerManager.isInteractive`. When the device is noninteractive, immediate and periodic workers complete without fetching or requesting a worker-side render; recovery work instead requests a retry. The immediate caller's render is independent of this gate. Immediate and periodic local updates do not wait for route eligibility, the repository mutex, or HTTP completion.

Workers compare published data before and after retrieval, including cancellation. This can include publication by another refresh while recovery waits for the repository mutex. Changed data requests rendering as a safety net alongside the observer. Before normal completion, interactive workers await pending Glance dispatch. Dispatch failures are logged without changing HTTP results or recovery's incomplete/unavailable-data retry policy. Cancellation retains the changed-data render signal but does not wait non-cancellably on dispatch. Neither signaling a revision nor awaiting `updateAll()` guarantees launcher display or durable delivery across process death. Unchanged data produces no post-fetch revision. The scheduler applies the periodic policy when the first widget is added or relevant settings change, and cancels periodic and recovery work when the last widget is removed.

### Rendering the widget

`WidgetManagerImpl.refresh()` is the common immediate entry point for app and widget actions. It requests rendering before enqueueing HTTP work. Each configuration commit requests one render directly and independently schedules missing-data recovery when required; immediate workers also request rendering when they start, to cover loss of the caller's process-local signal. The provider retains only compatibility handling for the old `com.w2sv.wifiwidget.action.REFRESH_DATA` PendingIntent, delegating to the manager; new code creates no such intents.

The application-scoped `WidgetRenderCoordinator` owns presentation revisions and coalesces `updateAll()` dispatch. Workers and the application collector share its dispatch mutex; already dispatched revisions are inexpensive to await. Active compositions observe revisions, independently of Glance session startup. Data invalidation and dispatch are separate: Android's `onUpdate()` invalidates before delegating to Glance, then initializes observers, reads configuration, checks completeness, and schedules eligible recovery. Rendering never schedules recovery; provider callbacks and the network observer own recovery checks.

The singleton `WidgetPresentationStateProvider` lazily caches only its latest successful revision and immutable state. A mutex serializes computation and rechecks the latest requested revision after waiting. Initial consumers and revision collectors share the same snapshot. A computation retains its starting revision, so a request made while it suspends remains observable after initial preparation. Delayed consumers reuse newer results; failures and cancellation do not populate the cache. No application-scoped presentation collector runs while widgets are idle.

Each computation reads configuration, Wi-Fi status, route availability, and `RemoteNetworkDataRepositoryImpl.widgetSnapshot()`, then uses the shared property-presentation provider. Configuration snapshots read the current committed DataStore value directly rather than relying on the replayed configuration observation flow, preventing rendering from using a stale configuration immediately after Apply. Route-dependent cache reconciliation precedes property resolution. Dimensions and widget IDs remain outside the cache; `WifiWidgetContent` resolves layout separately. Native `RemoteViews` is used only for labels requiring Android text-subscript spans. Neither state preparation nor rendering makes HTTP requests.

System `onUpdate()` events, including installation, restoration, and explicit configuration updates, invalidate presentation data. Active-session resizing/options changes use Glance's layout path without invalidation. Session initialization establishes a fresh baseline unless it overlaps another initial preparation for the current revision. Once preparations finish, an independently recreated session gets a new baseline, even if other compositions remain active or a newer cached revision exists. The coordinator retains only in-progress initialization tokens, and cleanup removes the exact token it acquired. There is no per-widget history, expiration interval, or extra revision counter. Where overlap cannot establish freshness, an extra computation is preferred. Initialization never dispatches `updateAll()` or schedules recovery.

**The widget's displayed update time is the time its presentation snapshot was prepared, not the time of the last successful HTTP refresh.** It may advance even if remote data was not fetched or the request failed.

### Concurrent remote retrievals

The repository mutex serializes retrievals. Missing-data callers recheck cache completeness after acquiring it, so foreground configuration recovery and widget recovery may independently request the same data without repeating satisfied fetches. Failed or incomplete groups remain recoverable.

Full-refresh callers capture an in-memory completed-refresh generation at repository invocation. After acquiring the mutex, they reconcile requirements and validate their own route eligibility. They reuse a newer qualifying completion only when its verified default route (including direct Wi-Fi/VPN classification), configuration, and reconciled cache still apply. A qualifying completion requires an executed full plan whose actual new results satisfy every enabled group; previously cached values cannot qualify failed HTTP. Public IP still allows an unavailable family once every enabled family was attempted and another enabled family succeeded.

Observed route or requirement transitions invalidate completion metadata permanently, even if they later return to an earlier value. Restored Wi-Fi cache values do not restore a completion. Missing-data requests never advance the generation. Independently initiated, non-overlapping full refreshes each execute HTTP; there is no time-based freshness window or cross-layer scheduling coordination. Rendering and publication retain their existing independent paths.

A separate in-memory reconciliation revision tracks observed default-network identity, verified transport classification, and remote-requirement changes under the cache lock, including before the first retrieval completes. Each fetch plan captures that revision under the same lock. After reconciling at completion, a full retrieval can advance the completed-refresh generation only if the revision is unchanged and its actual results satisfy the existing success criteria. An observed A → B → A transition during HTTP therefore prevents completion reuse even when the final identities match. Repeated unchanged observations, temporary loss of route identity or capabilities, ordinary publication, and successful retrieval do not advance the revision. A known different default network still counts as a transition even if its capabilities are not yet available.

The revision guard only controls deduplication eligibility: fetch-result acceptance and publication retain their existing boundary checks. A revision mismatch can still publish accepted values, but a waiting full-refresh caller executes its own plan. Transitions never observed by repository reconciliation remain outside this guarantee.

### Latency diagnostics and evaluation

Debug logs identify manual action receipt, work enqueue/start/completion (correlated by WorkManager ID), repository mutex wait, full versus missing-data fetch-plan execution, completeness skips and overlapping full-refresh reuse (including generation metadata), requested render revisions, Glance dispatch and duration, session initialization, presentation mutex wait, and presentation computation/reuse. Durations use a monotonic clock. Revision gaps are not reported as a conflation count because presentation-only invalidations also advance revisions. Composition-level revision logging remains during the on-device investigation and can be removed afterward. A completed `updateAll()` or prepared presentation is **not confirmation that the launcher displayed it**.

A deterministic pre-cache test established four presentation computations for two reads at one revision and two collectors of the next revision. The shared-cache equivalent requires two computations total, one per revision; overlapping session initializations also share a single computation. Independently initialized sessions request fresh baselines. These are computation-count checks, not device latency measurements.

Device performance evaluation remains separate from unit checks. Compare active sessions, expired sessions, ordinary process termination, force-stop (separately), multiple widget sizes, empty-cache startup, slow/failing/unavailable endpoints, and repeated refreshes during an active request. Record action-to-render-request time, enqueue-to-worker-start time, mutex wait, HTTP duration, presentation count/duration, session initialization, first visible update, and visibility of new remote data separately. Repeat visible-response measurements in an optimized non-debuggable build with its Baseline Profile installed. Debug logs and coroutine-test timings alone cannot establish launcher responsiveness.

## Remote-data cache and correctness

### Different views of cached data

`RemoteNetworkDataRepositoryImpl` separates retained data from data that can currently be published or displayed:

| Data view                      | Meaning                                                                                                                                                         |
|--------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Default-route cache            | Remote values and initialization state associated with the observed default HTTP route. A confirmed route change invalidates that route's current cache.        |
| Wi-Fi cache                    | Last-known values obtained over a verified **direct Wi-Fi** default route, retained separately and associated with its exact Android `Network` identity.        |
| Published `data` (`StateFlow`) | Values exposed only when the current default route has been verified. If route identity or capabilities are unavailable, publication hides the retained values. |
| `widgetSnapshot()`             | Widget-specific view: applicable current-route values, or eligible last-known direct-Wi-Fi values for the **same identifiable, still-connected Wi-Fi network**. |

When a route becomes temporarily unverifiable, the repository can retain values privately without publishing them as current. After a confirmed route change, a previously remembered direct-Wi-Fi cache may be restored for the same network identity, but fresh remote initialization is still due.

A VPN default route is a separate HTTP egress. Values fetched over that VPN are never relabeled as values fetched directly over the underlying Wi-Fi network. However, **if the VPN is the default route and no applicable VPN-derived values are available, the widget can still display its retained direct-Wi-Fi values** while the original Wi-Fi `Network` remains identifiable and connected. Those values describe an earlier Wi-Fi fetch and **must not be interpreted as the VPN's current public IP or location**.

The foreground home screen consumes verified, published default-route data rather than the widget-specific fallback snapshot.

### Request planning and recovery criteria

The repository derives remote requirements from the persisted configuration. IP-based location, coordinates, ISP, and ASN require `ip-api.com`; enabled public IPv4 and IPv6 require their respective `ipify` requests. Disabled data groups are not fetched.

A normal refresh attempts all enabled remote groups. Recovery creates a narrower plan based on which groups have been initialized or attempted. Requests can succeed independently, so a partial failure does not erase successful cached values for the same verified route.

**Recovery completion does not mean every individual property has a value.** Its criteria are group-based:

- **ip-api:** A successful response initializes that data group for the relevant configuration; individual requested fields may still be absent. Narrowing to a nonempty subset of those properties preserves initialization, provided Location, if still required, uses unchanged parameters. Removing Location makes its parameters irrelevant to the remaining properties. Removed values are still discarded. New properties, changed parameters for enabled Location, and confirmed route changes require initialization again; narrowing an uninitialized group never marks it initialized. Removing all IP-API requirements clears initialization, so enabling one later requires retrieval. These rules leave public-IP recovery independent and do not change explicit full refreshes.
- **Public IP:** At least one enabled IP version must have a cached successful result, and every enabled version must have been attempted. For example, IPv4 can succeed and IPv6 can fail without requiring recovery to retry IPv6 indefinitely. If all enabled public-IP requests fail, recovery remains incomplete.

A regular refresh can still try all enabled versions again. Recovery retries are intended to restore usable data, not to guarantee that every configured field is available.

### Validation and concurrency

The repository serializes asynchronous refreshes with a mutex and protects synchronous cache operations with a separate lock. It checks the default HTTP route and remote-data requirements when planning a request, then checks again before committing the result.

A result is discarded if the network identity or relevant configuration no longer matches at commit time. This guards against many stale results, but **cannot detect every route transition occurring entirely between those checks**. Reconciliation may itself publish changed or empty data, even when it makes no HTTP request.

The widget-specific `refreshForWidget()` also checks eligibility while creating its fetch plan, rather than relying only on an earlier worker check. `NetworkAvailabilitySnapshot.canRefreshWidgetRemoteData` requires connected Wi-Fi, an identifiable default network with the `INTERNET` capability, and either a direct-Wi-Fi or VPN default transport. The VPN may use a different underlying transport; the check does not prove that its HTTP traffic actually travels over Wi-Fi.

## Platform limits and unavailable values

### Battery Saver and noninteractive devices

Android may limit background connectivity or make network information temporarily inaccessible under [power-management restrictions](https://developer.android.com/about/versions/pie/power). The widget takes a network-availability snapshot during presentation and can show **“Restricted by Battery Saver”** for selected unresolved properties when Battery Saver is enabled, Wi-Fi is connected, and the relevant default-route information or Wi-Fi `LinkProperties` is unavailable.

The placeholder is a possible explanation, **not proof of why a value is missing**. If an accessible Wi-Fi link simply does not have a particular address type, the fallback does not appear. The foreground home screen uses normal resolution without this placeholder.

The worker's `isInteractive` check is separate from Battery Saver. There is no user-configurable low-battery refresh setting and no `BatteryNotLow` work constraint.

### Process, network, and permission limitations

Network callbacks can update a widget promptly only while the app process is alive. WorkManager can execute later after the process has been stopped, but its timing is not guaranteed. Android's [background execution restrictions](https://developer.android.com/develop/background-work/background-tasks/bg-work-restrictions) mean that every connectivity transition cannot be expected to trigger an immediate widget update. Later widget callbacks, process-start recovery checks, work, and user actions provide further opportunities for reconciliation and refresh.

SSID and BSSID are location-sensitive on Android and may be unavailable without location permission or enabled device location; reliable background widget access may require background location permission. Wi-Fi link properties, route identity, and default-egress capabilities can also be missing or ambiguous. When values cannot be resolved safely, the app omits them or shows an applicable widget placeholder rather than attributing them to the wrong network.

Remote services and network conditions can fail independently. A render remains useful even if remote requests fail, because local properties and valid cached values may still be available.

### External data services

Public IP addresses are retrieved from `api.ipify.org` / `api6.ipify.org` over HTTPS. IP-based location, ISP, ASN, and coordinates are retrieved from `ip-api.com`, which the current implementation contacts **over HTTP**. These lookups expose the requesting network's public IP to the service; the HTTP-based ip-api request and response are not protected by transport encryption. External lookups occur only when enabled properties require them.

For platform background-work and Wi-Fi behavior, see the [WorkManager documentation](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work), [background-task restrictions](https://developer.android.com/develop/background-work/background-tasks/bg-work-restrictions), and [Wi-Fi connection information rules](https://developer.android.com/about/versions/pie/android-9.0-changes-all).

## Intentional design decisions

### Diagnostic logging

Comprehensive logging, including configurations and network data, is
intentional. Logging is restricted to debug and explicitly opted-in
diagnostic builds; sensitive values in these logs are not a concern.
