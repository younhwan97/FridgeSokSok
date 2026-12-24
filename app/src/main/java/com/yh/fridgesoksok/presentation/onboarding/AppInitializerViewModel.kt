package com.yh.fridgesoksok.presentation.onboarding

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yh.fridgesoksok.BuildConfig
import com.yh.fridgesoksok.common.Logger
import com.yh.fridgesoksok.common.Resource
import com.yh.fridgesoksok.domain.model.LocalFood
import com.yh.fridgesoksok.domain.usecase.DeleteLocalFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.GetCountLocalFoodsUseCase
import com.yh.fridgesoksok.domain.usecase.InitializeLocalFoodsFromCsvUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.abs

private const val TAG = "AppInitializer"
private const val INITIAL_CSV_FILE = "initial.csv"
private const val MAX_DATA_DIFFERENCE_THRESHOLD = 30
// 배치 하나가 Room 트랜잭션 하나 (100개씩이면 1,280번 커밋되어 첫 실행이 느림)
private const val INSERT_BATCH_SIZE = 2000

// 로컬 사전이 이 앱 버전(versionCode)으로 이미 준비됐는지 기록
// (initial.csv 를 바꾸면 versionCode 도 올려야 다시 확인함; Play 업로드마다 올리므로 실사용엔 문제 없음)
private const val PREFS_NAME = "app_init"
private const val KEY_SEEDED_VERSION = "seeded_food_csv_version"

// initial.csv 의 값만 바뀌고 줄 수는 그대로면 개수 비교로는 알 수 없으므로, 값이 바뀔 때마다 이 숫자를 올림.
// 기록된 숫자가 이보다 작은 설치본은 업데이트 후 첫 실행에서 사전을 다시 넣음 (기록이 없으면 1).
// 2: 냉장 식품에 냉동 제품의 기한이 들어가 있던 5,398개 값 수정 (tools/dictionary/chilled-2026-12-corrections.csv)
// 3: 등록 정보에 있는 모든 이름을 영수증 규칙의 값으로 맞춤 (순대 30일 → 6일), 과자류 349개는 원래 값으로
//    (tools/dictionary/frozen-rule-2026-12-corrections.csv)
// 4: 만두, 볶음밥, 소시지, 슬라이스치즈, 라면, 식빵 여섯 이름 추가 (tools/dictionary/added-2026-12-names.csv).
//    여섯 줄은 줄 수 차이 기준(30)보다 적어서, 숫자를 올리지 않으면 업데이트한 설치본에 들어가지 않음
internal const val FOOD_DICTIONARY_REVISION = 4
private const val KEY_SEEDED_REVISION = "seeded_food_csv_revision"

/** 사전을 다시 넣어야 하는지: 줄 수가 크게 다르거나, 설치본의 사전이 이전 revision 일 때 */
internal fun needsReseed(dbCount: Int, csvCount: Int, seededRevision: Int): Boolean =
    abs(dbCount - csvCount) > MAX_DATA_DIFFERENCE_THRESHOLD || seededRevision < FOOD_DICTIONARY_REVISION

/** initial.csv 한 줄(음식명,유통기한(시간),카테고리ID)을 LocalFood 로. 형식이 다르면 null */
internal fun parseFoodCsvLine(line: String): LocalFood? {
    val tokens = line.split(",")
    if (tokens.size != 3) return null
    val hours = tokens[1].trim().toIntOrNull() ?: return null
    val categoryId = tokens[2].trim().toIntOrNull() ?: return null
    return LocalFood(tokens[0].trim(), categoryId, hours)
}

// 프로세스 전체에서 공유하는 초기화 락
private val initializationMutex = Mutex()

/**
 * 앱 초기화를 담당하는 ViewModel
 * 앱 최초 실행 시 검색어 추천을 위한 로컬 음식 데이터를 초기화
 */
@HiltViewModel
class AppInitializerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getCountLocalFoodsUseCase: GetCountLocalFoodsUseCase,
    private val initializeLocalFoodsFromCsvUseCase: InitializeLocalFoodsFromCsvUseCase,
    private val deleteLocalFoodsUseCase: DeleteLocalFoodsUseCase,
) : ViewModel() {

    private val _isInitializationCompleted = MutableStateFlow(false)
    val isInitializationCompleted = _isInitializationCompleted.asStateFlow()

    private val _initializationProgress = MutableStateFlow(0)
    val initializationProgress = _initializationProgress.asStateFlow()

    private val _processingStatus = MutableStateFlow("")
    val processingStatus = _processingStatus.asStateFlow()

    private var started = false

    /**
     * 로컬 데이터 초기화 시작 (화면당 한 번만 실행)
     */
    fun start() {
        if (started) return
        started = true
        Logger.i(TAG, "로컬 데이터 초기화 시작")
        _initializationProgress.value = 0
        checkAndInitialize()
    }

    /**
     * 로컬 DB의 데이터 개수를 확인하여 초기화 필요 여부 판단
     */
    private fun checkAndInitialize() {
        viewModelScope.launch {
            // Activity 가 겹쳐 생성되어도 개수 확인~삽입이 동시에 실행되지 않도록 프로세스 단위로 직렬화
            initializationMutex.withLock {
                checkAndInitializeLocked()
            }
        }
    }

    private suspend fun checkAndInitializeLocked() {
        try {
            // 이미 이 버전으로 확인을 마쳤으면 4MB CSV 읽기와 12만 행 COUNT 를 건너뜀 (매 실행 ~0.5초 절약)
            val seededVersion = withContext(Dispatchers.IO) {
                prefs().getInt(KEY_SEEDED_VERSION, -1)
            }
            if (seededVersion == BuildConfig.VERSION_CODE) {
                Logger.d(TAG, "로컬 데이터 초기화 스킵 (버전 기록 일치)")
                _initializationProgress.value = 100
                completeInitialization()
                return
            }

            _initializationProgress.value = 10

            // DB 개수 확인
            var dbCount = 0
            getCountLocalFoodsUseCase().collect { result ->
                when (result) {
                    is Resource.Success -> {
                        dbCount = result.data ?: 0
                    }
                    is Resource.Error -> {
                        Logger.e(TAG, "로컬 데이터 개수 조회 실패: ${result.message}")
                    }
                    is Resource.Loading -> Unit
                }
            }

            _initializationProgress.value = 30

            // CSV 개수 확인
            val expectedCount = withContext(Dispatchers.IO) {
                getLineCountFromAssets(INITIAL_CSV_FILE)
            }

            _initializationProgress.value = 40

            val seededRevision = withContext(Dispatchers.IO) {
                prefs().getInt(KEY_SEEDED_REVISION, 1)
            }
            Logger.d(TAG, "DB 데이터 수: $dbCount, CSV 데이터 수: $expectedCount, 사전 revision: $seededRevision")

            // 데이터 개수 차이가 임계값을 초과하거나 사전 값이 바뀌었으면 재초기화
            if (needsReseed(dbCount, expectedCount, seededRevision)) {
                Logger.i(TAG, "데이터 차이가 크거나 사전이 바뀌어 재초기화 수행")
                initializeFoodsFromCsv()
            } else {
                Logger.d(TAG, "로컬 데이터 초기화 스킵")
                markSeeded()
                _initializationProgress.value = 100
                completeInitialization()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "초기화 확인 중 예외 발생: ${e.message}", e)
            _initializationProgress.value = 100
            completeInitialization()
        }
    }

    /**
     * CSV 파일에서 음식 데이터를 읽어 DB에 초기화
     */
    private suspend fun initializeFoodsFromCsv() {
        try {
            val parsedFoods = withContext(Dispatchers.IO) {
                parseCsvFromAssets()
            }
            _initializationProgress.value = 50

            if (parsedFoods.isEmpty()) {
                Logger.e(TAG, "CSV 파싱 결과가 비어있음")
                _initializationProgress.value = 100
                completeInitialization()
                return
            }

            Logger.d(TAG, "CSV에서 ${parsedFoods.size}개 항목 파싱 완료")

            // 기존 데이터를 지우고 다시 삽입 (중단된 초기화로 남은 데이터에 중복 추가되는 것을 방지)
            deleteLocalFoodsUseCase().first { it !is Resource.Loading }

            // 배치 단위로 삽입하면서 진행률 업데이트
            val batchSize = INSERT_BATCH_SIZE
            val totalCount = parsedFoods.size
            var processedCount = 0
            var hasFailedBatch = false

            parsedFoods.chunked(batchSize).forEach { batch ->
                initializeLocalFoodsFromCsvUseCase(batch).collect { result ->
                    when (result) {
                        is Resource.Success -> {
                            processedCount += batch.size
                            // 50%부터 100%까지 매핑 (파싱이 50%까지 차지)
                            val progress = 50 + (processedCount * 50 / totalCount)
                            _initializationProgress.value = progress
                            _processingStatus.value = "$processedCount / $totalCount"
                        }
                        is Resource.Error -> {
                            Logger.e(TAG, "배치 삽입 실패: ${result.message}")
                            hasFailedBatch = true
                        }
                        is Resource.Loading -> Unit
                    }
                }
            }

            _processingStatus.value = ""

            Logger.i(TAG, "로컬 데이터 초기화 완료")
            if (!hasFailedBatch) markSeeded()
            _initializationProgress.value = 100
            completeInitialization()

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "CSV 파싱 중 예외 발생: ${e.message}", e)
            _initializationProgress.value = 100
            completeInitialization()
        }
    }

    /**
     * CSV 파일 파싱
     * 형식: 음식명,유통기한(시간),카테고리ID
     */
    private fun parseCsvFromAssets(): List<LocalFood> {
        return try {
            context.assets.open(INITIAL_CSV_FILE).use { inputStream ->
                inputStream.bufferedReader().readLines().mapNotNull { line ->
                    parseCsvLine(line)
                }
            }
        } catch (e: Exception) {
            Logger.e(TAG, "CSV 파일 읽기 실패: ${e.message}", e)
            emptyList()
        }
    }

    /**
     * CSV 한 줄을 파싱하여 LocalFood 객체로 변환
     */
    private fun parseCsvLine(line: String): LocalFood? =
        parseFoodCsvLine(line).also { if (it == null) Logger.d(TAG, "잘못된 CSV 형식: $line") }

    /**
     * Assets 파일의 라인 수 카운트
     */
    private fun getLineCountFromAssets(fileName: String): Int {
        return try {
            context.assets.open(fileName).use { inputStream ->
                inputStream.bufferedReader().useLines { lines ->
                    lines.count()
                }
            }
        } catch (e: Exception) {
            Logger.e(TAG, "파일 라인 수 카운트 실패: ${e.message}", e)
            0
        }
    }

    private fun prefs() = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // 정상적으로 확인/삽입을 마친 경우에만 기록 (중간에 실패하면 다음 실행에서 다시 확인)
    private suspend fun markSeeded() = withContext(Dispatchers.IO) {
        prefs().edit(commit = true) {
            putInt(KEY_SEEDED_VERSION, BuildConfig.VERSION_CODE)
            putInt(KEY_SEEDED_REVISION, FOOD_DICTIONARY_REVISION)
        }
    }

    /**
     * 초기화 완료 처리
     */
    private fun completeInitialization() {
        _isInitializationCompleted.value = true
    }
}
