# Third-Party Notices

Short Blocker uses the following third-party open-source libraries, as declared in [`gradle/libs.versions.toml`](gradle/libs.versions.toml) and [`app/build.gradle.kts`](app/build.gradle.kts). All rights in these components belong to their respective copyright holders.

## Runtime & UI Dependencies (Apache License 2.0)

| Component | Artifact / Group | Version | License |
| :--- | :--- | :--- | :--- |
| **Kotlin & Compose Compiler Plugin** | `org.jetbrains.kotlin.plugin.compose` | `2.2.10` | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **AndroidX Core KTX** | `androidx.core:core-ktx` | `1.16.0` | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **AndroidX Lifecycle Runtime KTX** | `androidx.lifecycle:lifecycle-runtime-ktx` | `2.8.7` | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **AndroidX Lifecycle Runtime Compose** | `androidx.lifecycle:lifecycle-runtime-compose` | `2.8.7` | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **AndroidX Activity Compose** | `androidx.activity:activity-compose` | `1.10.1` | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **Jetpack Compose BOM** | `androidx.compose:compose-bom` | `2025.10.00` | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **Jetpack Compose UI** | `androidx.compose.ui:ui`, `ui-graphics`, `ui-tooling-preview` | Managed by BOM | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **Jetpack Compose Material 3** | `androidx.compose.material3:material3` | Managed by BOM | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |

## Build & Test Tooling (Not Bundled in Release APK)

| Component | Artifact / Group | Version | License |
| :--- | :--- | :--- | :--- |
| **Android Gradle Plugin** | `com.android.application` | `9.1.0` | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **Jetpack Compose Debug Tooling** | `androidx.compose.ui:ui-tooling`, `ui-test-manifest` | Managed by BOM | [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) |
| **JUnit 4** *(unit tests only)* | `junit:junit` | `4.13.2` | [EPL-1.0](https://www.eclipse.org/legal/epl-v10.html) |

---

### Apache License 2.0 Notice

```text
Licensed under the Apache License, Version 2.0 (the "License");
you may not use these files except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
