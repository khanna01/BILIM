// 한국어 문구. 네 언어 파일은 key가 같아야 한다(npm run check:i18n).
// {name}은 값이 들어갈 자리다. 영어의 '{n} day | {n} days'는 단수와 복수이고, 나머지 언어는 하나만 적는다.
export default {
  app: { name: '빌림' },
  language: { label: '화면 언어', auto: '자동 (기기 설정)' },
  // 화면 설정 메뉴(DisplaySettings.vue)
  display: {
    title: '화면 설정',
    theme: '테마',
    auto: '자동',
    light: '라이트',
    dark: '다크',
    autoHint: '자동은 기기 설정을 따릅니다.',
  },

  // 여러 화면이 함께 쓰는 말
  common: {
    loading: '불러오는 중입니다.',
    empty: '표시할 내용이 없습니다.',
    retry: '다시 시도',
    processing: '처리 중…',
    close: '닫기',
    cancel: '취소',
    save: '저장',
    backToList: '목록',
    all: '전체',
    search: '검색',
    keyword: '검색어',
    pagination: '페이지 이동',
    previous: '이전',
    next: '다음',
    caseUnit: '건', // StatCard의 숫자 뒤에 붙는 단위
  },

  // 브라우저 탭 제목
  page: {
    login: '로그인',
    signup: '회원가입',
    serverError: '연결 오류',
    notFound: '페이지를 찾을 수 없음',
    items: '물품 목록',
    itemDetail: '물품 상세',
    rentals: '내 대여',
    rentalDetail: '대여 상세',
    myInfo: '내 정보',
    adminDashboard: '관리 현황',
    adminItems: '물품 관리',
    adminItemNew: '물품 등록',
    adminItemDetail: '물품 상세·수정',
    adminRentals: '대여 관리',
    adminReturns: '반납 신청 관리',
    adminOverdue: '연체 관리',
    adminMembers: '회원 관리',
    adminMemberDetail: '회원 상세',
  },

  nav: {
    member: '주요 메뉴',
    admin: '관리 메뉴',
    returns: '반납 신청',
    adminRole: '관리자',
    userName: '{name} 님',
    logout: '로그아웃',
  },

  // 서버의 상태 값(src/constants/status.js)
  status: {
    item: {
      AVAILABLE: '대여 가능',
      RENTED: '대여 중',
      REPAIR: '수리 중',
      LOST: '분실',
      DISPOSED: '폐기',
    },
    rental: {
      RENTED: '대여 중',
      RETURN_PENDING: '반납 대기',
      OVERDUE: '연체',
      RETURNED: '반납 완료',
      RETURNED_LATE: '지연 반납',
    },
    returnRequest: {
      PENDING: '대기',
      COMPLETED: '완료',
      REJECTED: '반려',
      CANCELLED: '취소',
    },
    member: {
      ACTIVE: '정상',
      SUSPENDED: '이용 정지',
      WITHDRAWN: '탈퇴',
    },
  },

  auth: {
    slogan1: '함께 쓰는 물품,',
    slogan2: '더 편하게 빌리고',
    slogan3: '정확하게 돌려주기.',
    intro: '우리 공간의 공용 물품을 한곳에서 관리해요.',
    email: '이메일',
    emailPlaceholder: '이메일을 입력하세요',
    emailInvalid: '올바른 이메일 형식이 아닙니다.',
    password: '비밀번호',
    passwordPlaceholder: '비밀번호를 입력하세요',
    passwordConfirm: '비밀번호 확인',
    passwordRule: '8자 이상 20자 이하',
    passwordLength: '비밀번호는 8자 이상 20자 이하로 입력해주세요.',
    passwordCharacters: '비밀번호에는 영문, 숫자, 특수문자만 사용할 수 있습니다.',
    passwordDifferent: '비밀번호가 서로 다릅니다.',
    name: '이름',
    namePlaceholder: '이름을 입력하세요',
    nameRequired: '이름을 입력해주세요.',
  },

  login: {
    title: '다시 만나 반가워요',
    description: '회원 또는 관리자 계정으로 로그인하세요.',
    submit: '로그인',
    toSignup: '계정이 없나요? 회원가입',
    expired: '로그인이 만료되었습니다. 다시 로그인해 주세요.',
    joined: '가입이 완료되었습니다. 로그인해 주세요.',
    passwordChanged: '비밀번호를 변경했습니다. 새 비밀번호로 로그인해 주세요.',
    withdrawn: '탈퇴가 완료되었습니다. 그동안 이용해 주셔서 감사합니다.',
  },

  signup: {
    title: '빌림 시작하기',
    description: '회원 계정을 만들어 물품을 이용하세요.',
    submit: '회원가입',
    toLogin: '이미 가입했나요? 로그인',
  },

  // 물품 분류 이름. 서버에 저장하는 값은 한국어이다(src/constants/categories.js).
  category: {
    camera: '카메라',
    laptop: '노트북',
    filming: '촬영 장비',
    audio: '음향',
    etc: '기타',
    none: '미분류',
  },

  unit: { days: '{n}일' },

  item: {
    managementCode: '관리번호',
    category: '분류',
    photoAlt: '{name} 사진',
    emptyPage: '이 쪽에는 물품이 없습니다.',
    emptyFiltered: '조건에 맞는 물품이 없습니다.',
    emptyAll: '등록된 물품이 없습니다.',
  },

  itemList: {
    title: '필요한 물품을 찾아보세요',
    description: '우리 공간의 물품을 함께 사용하고, 정해진 시간에 돌려주세요.',
    keyword: '물품명',
    status: '대여 상태',
    clearFilter: '조건 지우기',
    detail: '상세 보기',
    detailOf: '{name} 상세 보기',
  },

  itemDetail: {
    description: '대여 전 물품 상태와 안내를 확인해 주세요.',
    maxDays: '최대 대여 기간',
    guide: '물품 안내',
    noGuide: '등록된 안내가 없습니다.',
    notice: '반납 신청 후 관리자가 실물을 확인하면 반납이 완료됩니다. 대여 개수 제한은 없습니다.',
  },

  myInfo: {
    description: '계정 정보와 서비스 이용 상태를 확인하세요.',
    joinedAt: '가입일',
    role: '역할',
    roleAdmin: '관리자',
    roleMember: '일반 회원',
    suspended: '이용이 정지되어 새로 대여할 수 없습니다. 물품 조회와 반납 신청은 할 수 있습니다.',
    overdue: '연체 중인 물품이 있어 새로 대여할 수 없습니다. 내 대여에서 확인하고 반납해 주세요.',
    active: '현재 정상적으로 서비스를 이용할 수 있습니다.',
    toRentals: '내 대여 보기',
    edit: '내 정보 수정',
    saved: '내 정보를 수정했습니다.',
    emailReadonly: '이메일 (수정 불가)',
    emailHint: '로그인에 쓰는 이메일이라 바꿀 수 없습니다.',
  },

  changePassword: {
    title: '비밀번호 변경',
    notice:
      '바꾸면 지금 쓰는 기기를 포함해 모든 기기에서 로그아웃됩니다. 새 비밀번호로 다시 로그인해 주세요.',
    current: '현재 비밀번호',
    currentRequired: '현재 비밀번호를 입력해주세요.',
    new: '새 비밀번호',
    newConfirm: '새 비밀번호 확인',
    submit: '변경하기',
    noResponse:
      '서버의 응답을 받지 못했습니다. 이미 변경됐을 수 있으니 로그인이 풀리면 새 비밀번호로 로그인해 보세요.',
  },

  withdraw: {
    title: '회원 탈퇴',
    irreversible: '탈퇴하면 되돌릴 수 없고, 같은 이메일로 다시 가입할 수 없습니다.',
    historyKept: '대여·반납 기록은 지워지지 않고 남습니다.',
    rentalBlocks: '관리자가 반납을 확인하지 않은 대여가 있으면 탈퇴할 수 없습니다.',
    submit: '탈퇴하기',
    adminForbidden: '관리자 계정은 탈퇴할 수 없습니다.',
    noResponse:
      '서버의 응답을 받지 못했습니다. 이미 탈퇴됐을 수 있으니 잠시 후 다시 로그인되는지 확인해 주세요.',
  },

  notFound: {
    title: '페이지를 찾을 수 없습니다',
    description: '주소가 바뀌었거나 없는 페이지입니다.',
    home: '처음으로',
  },
  serverError: {
    title: '서버에 연결할 수 없습니다',
    description: '잠시 후 다시 시도해 주세요. 로그인 상태는 그대로 유지됩니다.',
  },
  placeholder: '준비 중인 화면입니다.',
  leaveConfirm: '저장하지 않은 내용이 있습니다. 나갈까요?',

  // 오류 code별 문구. 앞의 둘은 화면에서 붙이는 code이고 나머지는 백엔드 ErrorCode.java와 같다.
  // 한국어 화면은 서버가 보낸 message를 먼저 쓴다(src/api/errors.js).
  error: {
    UNKNOWN_ERROR: '요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.',
    NETWORK_ERROR: '서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요.',
    INVALID_INPUT: '입력값을 확인해 주세요.',
    INTERNAL_SERVER_ERROR: '요청 처리 중 오류가 발생했습니다.',
    MEMBER_NOT_FOUND: '회원을 찾을 수 없습니다.',
    DUPLICATE_EMAIL: '이미 가입된 이메일입니다.',
    INVALID_CREDENTIALS: '이메일 또는 비밀번호가 일치하지 않습니다.',
    PASSWORD_MISMATCH: '현재 비밀번호가 일치하지 않습니다.',
    UNRETURNED_RENTAL_EXISTS: '반납이 끝나지 않은 대여가 있어 탈퇴할 수 없습니다.',
    INVALID_ACCESS_TOKEN: '유효하지 않은 액세스 토큰입니다.',
    EXPIRED_ACCESS_TOKEN: '만료된 액세스 토큰입니다.',
    INVALID_REFRESH_TOKEN: '유효하지 않은 리프레시 토큰입니다.',
    INVALID_SESSION: '유효하지 않은 로그인 세션입니다.',
    UNAUTHORIZED: '인증이 필요합니다.',
    FORBIDDEN: '접근 권한이 없습니다.',
    INVALID_ITEM_STATUS: '등록할 수 없는 물품 상태입니다.',
    DUPLICATE_MANAGEMENT_CODE: '이미 등록된 관리번호입니다.',
    ITEM_NOT_FOUND: '물품을 찾을 수 없습니다.',
    ITEM_NOT_DISPOSABLE: '폐기할 수 없는 물품 상태입니다.',
    ITEM_IN_USE: '진행 중인 대여나 대기 요청이 있어 폐기할 수 없습니다.',
    ITEM_STATUS_NOT_CHANGEABLE: '현재 상태에서 변경할 수 없는 물품 상태입니다.',
    INVALID_ITEM_IMAGE: '2,500만 화소 이하의 JPG 또는 PNG 사진만 올릴 수 있습니다.',
    ITEM_IMAGE_TOO_LARGE: '사진은 한 장에 5MB, 한 번에 5장까지 올릴 수 있습니다.',
    ITEM_IMAGE_LIMIT_EXCEEDED: '사진은 물품마다 5장까지 등록할 수 있습니다.',
    ITEM_IMAGE_NOT_FOUND: '사진을 찾을 수 없습니다.',
    AI_NOT_CONFIGURED: 'AI 기능이 아직 설정되지 않았습니다. 직접 입력해 주세요.',
    AI_REQUEST_FAILED: 'AI가 답하지 못했습니다. 다시 시도하거나 직접 입력해 주세요.',
    RENTAL_NOT_FOUND: '대여를 찾을 수 없습니다.',
    RETURN_NOT_FOUND: '반납 신청을 찾을 수 없습니다.',
    RETURN_CONFLICT: '현재 상태에서는 반납을 처리할 수 없습니다.',
    RETURN_PENDING: '이미 반납 신청이 대기 중입니다.',
    MEMBER_NOT_RENTABLE: '대여가 불가능한 회원입니다.',
    OVERDUE_RENTAL_EXISTS: '연체 중인 물품이 있어 대여할 수 없습니다.',
    ITEM_NOT_AVAILABLE: '대여 가능한 상태의 물품이 아닙니다.',
    ACTIVE_RENTAL_EXISTS: '이미 대여 중인 물품입니다.',
  },
}
