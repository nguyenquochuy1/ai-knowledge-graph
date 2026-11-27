import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';

const resources = {
  vn: {
    translation: {
      "app.title": "AI KNOWLEDGE GRAPH",
      "nav.dashboard": "Bảng Điều Khiển",
      "nav.projects": "Dự án",
      "nav.graph": "Khám phá Đồ thị",
      "nav.upload": "Tải lên Tài liệu",
      "nav.chat": "AI Chat",
      "nav.sourceCode": "Mã Nguồn",
      "nav.jira": "Đồng bộ Jira",
      "nav.analytics": "Phân tích Nâng cao",
      "nav.label.navigation": "ĐIỀU HƯỚNG",
      "nav.label.language": "NGÔN NGỮ",
      "nav.label.project": "DỰ ÁN",
      
      "type.DOCUMENT": "Tài liệu",
      "type.SCREEN": "Màn hình",
      "type.REQUIREMENT": "Yêu cầu",
      "type.API": "API",
      "type.SERVICE": "Service",
      "type.DATABASE": "Cơ sở dữ liệu",
      "type.TABLE": "Bảng (Table)",
      "type.TEST_CASE": "Test Case",
      "type.JIRA_TASK": "Jira Task",
      "type.JIRA_STORY": "Jira Story",
      "type.JIRA_BUG": "Jira Bug",
      "type.JIRA_EPIC": "Jira Epic",
      "type.PROJECT": "Dự án",
      "type.ACTION": "Hành động",
      
      "graph.filters": "Bộ lọc",
      "graph.noData": "Vui lòng chọn hoặc tạo dự án để hiển thị Graph",
      "graph.loading": "Đang tải biểu đồ...",
      
      "detail.overview": "TỔNG QUAN",
      "detail.evidence": "TÀI LIỆU GỐC",
      "detail.connections": "LIÊN KẾT",
      
      "detail.name": "Tên",
      "detail.description": "Mô tả",
      "detail.businessId": "Business ID",
      "detail.type": "Loại",
      "detail.status": "Trạng thái",
      "detail.confidence": "Độ tin cậy",
      "detail.createdAt": "Thời gian tạo",
      "detail.updatedAt": "Chỉnh sửa lần cuối",
      
      "detail.action.verify": "Xác nhận",
      "detail.action.reject": "Từ chối",
      "detail.action.delete": "Xóa",
      
      "detail.source.document": "Tài liệu",
      "detail.source.page": "Trang",
      "detail.source.text": "Đoạn trích",
      
      "detail.conn.requirements": "Yêu cầu",
      "detail.conn.screens": "Màn hình",
      "detail.conn.apis": "API",
      "detail.conn.services": "Service",
      "detail.conn.tables": "Database/Table",
      "detail.conn.jira": "Jira Task",
      "detail.conn.other": "Khác"
    }
  },
  en: {
    translation: {
      "app.title": "AI KNOWLEDGE GRAPH",
      "nav.dashboard": "Dashboard",
      "nav.projects": "Projects",
      "nav.graph": "Graph Explorer",
      "nav.upload": "Upload Documents",
      "nav.chat": "AI Chat",
      "nav.sourceCode": "Source Code",
      "nav.jira": "Jira Integration",
      "nav.analytics": "Advanced Analytics",
      "nav.label.navigation": "NAVIGATION",
      "nav.label.language": "LANGUAGE",
      "nav.label.project": "PROJECT",
      
      "type.DOCUMENT": "Document",
      "type.SCREEN": "Screen",
      "type.REQUIREMENT": "Requirement",
      "type.API": "API",
      "type.SERVICE": "Service",
      "type.DATABASE": "Database",
      "type.TABLE": "Table",
      "type.TEST_CASE": "Test Case",
      "type.JIRA_TASK": "Jira Task",
      "type.JIRA_STORY": "Jira Story",
      "type.JIRA_BUG": "Jira Bug",
      "type.JIRA_EPIC": "Jira Epic",
      "type.PROJECT": "Project",
      "type.ACTION": "Action",
      
      "graph.filters": "Filters",
      "graph.noData": "Please select or create a project to view the Graph",
      "graph.loading": "Loading graph...",
      
      "detail.overview": "OVERVIEW",
      "detail.evidence": "SOURCE EVIDENCE",
      "detail.connections": "CONNECTIONS",
      
      "detail.name": "Name",
      "detail.description": "Description",
      "detail.businessId": "Business ID",
      "detail.type": "Type",
      "detail.status": "Status",
      "detail.confidence": "Confidence",
      "detail.createdAt": "Created At",
      "detail.updatedAt": "Last Updated",
      
      "detail.action.verify": "Verify",
      "detail.action.reject": "Reject",
      "detail.action.delete": "Delete",
      
      "detail.source.document": "Document",
      "detail.source.page": "Page",
      "detail.source.text": "Excerpt",
      
      "detail.conn.requirements": "Requirements",
      "detail.conn.screens": "Screens",
      "detail.conn.apis": "APIs",
      "detail.conn.services": "Services",
      "detail.conn.tables": "Databases/Tables",
      "detail.conn.jira": "Jira Tasks",
      "detail.conn.other": "Other"
    }
  },
  ja: {
    translation: {
      "app.title": "AI ナレッジグラフ",
      "nav.dashboard": "ダッシュボード",
      "nav.projects": "プロジェクト",
      "nav.graph": "グラフ",
      "nav.upload": "ドキュメントアップロード",
      "nav.chat": "AIチャット",
      "nav.sourceCode": "ソースコード",
      "nav.jira": "Jira連携",
      "nav.analytics": "高度な分析",
      "nav.label.navigation": "ナビゲーション",
      "nav.label.language": "言語",
      "nav.label.project": "プロジェクト",
      
      "type.DOCUMENT": "ドキュメント",
      "type.SCREEN": "画面",
      "type.REQUIREMENT": "要件",
      "type.API": "API",
      "type.SERVICE": "サービス",
      "type.DATABASE": "データベース",
      "type.TABLE": "テーブル",
      "type.TEST_CASE": "テストケース",
      "type.JIRA_TASK": "Jiraタスク",
      "type.JIRA_STORY": "Jiraストーリー",
      "type.JIRA_BUG": "Jiraバグ",
      "type.JIRA_EPIC": "Jiraエピック",
      "type.PROJECT": "プロジェクト",
      "type.ACTION": "アクション",
      
      "graph.filters": "フィルター",
      "graph.noData": "グラフを表示するにはプロジェクトを選択または作成してください",
      "graph.loading": "グラフを読み込み中...",
      
      "detail.overview": "概要",
      "detail.evidence": "抽出元",
      "detail.connections": "関連",
      
      "detail.name": "名前",
      "detail.description": "説明",
      "detail.businessId": "ビジネスID",
      "detail.type": "タイプ",
      "detail.status": "ステータス",
      "detail.confidence": "信頼度",
      "detail.createdAt": "作成日時",
      "detail.updatedAt": "最終更新日時",
      
      "detail.action.verify": "承認",
      "detail.action.reject": "却下",
      "detail.action.delete": "削除",
      
      "detail.source.document": "ドキュメント",
      "detail.source.page": "ページ",
      "detail.source.text": "抜粋",
      
      "detail.conn.requirements": "要件",
      "detail.conn.screens": "画面",
      "detail.conn.apis": "API",
      "detail.conn.services": "サービス",
      "detail.conn.tables": "データベース・テーブル",
      "detail.conn.jira": "Jiraタスク",
      "detail.conn.other": "その他"
    }
  }
};

i18n
  .use(initReactI18next)
  .init({
    resources,
    lng: "vn", // default language
    fallbackLng: "en",
    interpolation: {
      escapeValue: false // react already safes from xss
    }
  });

export default i18n;
