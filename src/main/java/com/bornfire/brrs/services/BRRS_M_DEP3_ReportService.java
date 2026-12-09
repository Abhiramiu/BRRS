package com.bornfire.brrs.services;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.io.Serializable;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Date;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import javax.persistence.Column;
import javax.persistence.Id;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.servlet.http.HttpServletRequest;
import javax.transaction.Transactional;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hibernate.SessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.ui.Model;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;

import com.bornfire.brrs.entities.UserProfileRep;

// ------------------------------
// SERVICE FOR M_DEP3 REPORTS
// ------------------------------
@Component
@Service
public class BRRS_M_DEP3_ReportService {
	private static final Logger logger = LoggerFactory.getLogger(BRRS_M_DEP3_ReportService.class);

	@Autowired
	private Environment env;

	@Autowired
	SessionFactory sessionFactory;

	@Autowired
	AuditService auditService;

	@Autowired
	UserProfileRep userProfileRep;

	SimpleDateFormat dateformat = new SimpleDateFormat("dd-MMM-yyyy");

	// ------------------------------
	// GET SUMMARY VIEW FOR M_DEP3
	// ------------------------------
	public ModelAndView getM_DEP3View(String reportId, String fromdate, String todate, String currency, String dtltype,
			Pageable pageable, String type, BigDecimal version, HttpServletRequest req1, Model md) {
		ModelAndView mv = new ModelAndView();

		String userid = (String) req1.getSession().getAttribute("USERID");
		System.out.println("User Id Maker and Checker: " + userid);
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);

		// Modify is allowed only on the highest version of the report date.
		// Non-RESUB screens are not version-restricted.
		boolean isLatestVersion = true;
		if ("RESUB".equalsIgnoreCase(type)) {
			try {
				BigDecimal highestVersion = getMaxVersionAcrossTables1(dateformat.parse(todate));
				if (highestVersion == null) {
					isLatestVersion = (version == null);
				} else {
					isLatestVersion = (version != null && version.compareTo(highestVersion) == 0);
				}
			} catch (ParseException e) {
				e.printStackTrace();
				isLatestVersion = false; // unreadable date: keep the screen read-only
			}
		}
		mv.addObject("isLatestVersion", isLatestVersion);

		if (type.equals("ARCHIVAL") & version != null) {
			List<M_DEP3_Archival_Summary_Entity> T1Master = new ArrayList<M_DEP3_Archival_Summary_Entity>();

			try {
				Date d1 = dateformat.parse(todate);
				T1Master = jdbcTemplate.query(
						"select * from BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY where REPORT_DATE = ? and REPORT_VERSION = ?",
						new Object[] { dateformat.parse(todate), version },
						new M_DEP3_Archival_Summary_EntityRowMapper());
			} catch (ParseException e) {
				e.printStackTrace();
			}

			mv.addObject("reportsummary", T1Master);

		} else if ("RESUB".equals(type) && version != null) {
			// Resubmission: past months are moved to the archival table by the procedure,
			// so read the selected report date + version from the archival summary table
			List<M_DEP3_Archival_Summary_Entity> T1Master = new ArrayList<M_DEP3_Archival_Summary_Entity>();

			try {
				T1Master = jdbcTemplate.query(
						"select * from BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY where REPORT_DATE = ? and REPORT_VERSION = ?",
						new Object[] { dateformat.parse(todate), version },
						new M_DEP3_Archival_Summary_EntityRowMapper());
			} catch (ParseException e) {
				e.printStackTrace();
			}

			mv.addObject("reportsummary", T1Master);

		} else {
			List<M_DEP3_Summary_Entity> T1Master = new ArrayList<M_DEP3_Summary_Entity>();

			try {
				Date d1 = dateformat.parse(todate);
				T1Master = jdbcTemplate.query("SELECT * FROM BRRS_M_DEP3_SUMMARYTABLE WHERE REPORT_DATE = ?",
						new Object[] { dateformat.parse(todate) }, new M_DEP3_Summary_EntityRowMapper());

			} catch (ParseException e) {
				e.printStackTrace();
			}
			mv.addObject("reportsummary", T1Master);

		}

		// T1rep = t1CurProdServiceRepo.getT1CurProdServices(d1);
		mv.setViewName("BRRS/M_DEP3");
		mv.addObject("displaymode", "summary");
		System.out.println("scv" + mv.getViewName());
		return mv;
	}

	// ------------------------------
	// GET DETAILS VIEW FOR M_DEP3
	// ------------------------------
	public ModelAndView getM_DEP3currentDtl(String reportId, String fromdate, String todate, String currency,
			String dtltype, Pageable pageable, String filter, String type, String version, HttpServletRequest req1,
			Model md) {

		int pageSize = pageable != null ? pageable.getPageSize() : 10;
		int currentPage = pageable != null ? pageable.getPageNumber() : 0;
		int totalPages = 0;

		ModelAndView mv = new ModelAndView();

		String userid = (String) req1.getSession().getAttribute("USERID");
		System.out.println("User Id Maker and Checker: " + userid);
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);

		// Session hs = sessionFactory.getCurrentSession();

		try {
			Date parsedDate = null;

			if (todate != null && !todate.isEmpty()) {
				parsedDate = dateformat.parse(todate);
			}

			String reportLable = null;
			String reportAddlCriteria_1 = null;
			// ✅ Split filter string into rowId & columnId
			if (filter != null && filter.contains(",")) {
				String[] parts = filter.split(",");
				if (parts.length >= 2) {
					reportLable = parts[0];
					reportAddlCriteria_1 = parts[1];
				}
			}

			System.out.println(type);
			if ("ARCHIVAL".equals(type) && version != null) {

				List<M_DEP3_Archival_Detail_Entity> T1Dt1;

				if (reportLable != null && reportAddlCriteria_1 != null) {
					T1Dt1 = jdbcTemplate.query(
							"select * from BRRS_M_DEP3_ARCHIVALTABLE_DETAIL where REPORT_LABEL =? and REPORT_ADDL_CRITERIA_1=? AND REPORT_DATE=? AND DATA_ENTRY_VERSION=?",
							new Object[] { reportLable, reportAddlCriteria_1, parsedDate, version },
							new M_DEP3_Archival_Detail_EntityRowMapper());
				} else {
					T1Dt1 = jdbcTemplate.query(
							"select * from BRRS_M_DEP3_ARCHIVALTABLE_DETAIL where REPORT_DATE=? AND DATA_ENTRY_VERSION=?",
							new Object[] { parsedDate, version }, new M_DEP3_Archival_Detail_EntityRowMapper());

					totalPages = jdbcTemplate.queryForObject(
							"SELECT COUNT(*) FROM BRRS_M_DEP3_ARCHIVALTABLE_DETAIL WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND DATA_ENTRY_VERSION = ?",
							new Object[] { parsedDate, version }, Integer.class);

					mv.addObject("pagination", "YES");
				}

				mv.addObject("reportdetails", T1Dt1);
				mv.addObject("reportmaster12", T1Dt1);

				System.out.println("ARCHIVAL COUNT: " + (T1Dt1 != null ? T1Dt1.size() : 0));
			} else {
				// 🔹 Current branch
				List<M_DEP3_Detail_Entity> T1Dt1;

				if (reportLable != null && reportAddlCriteria_1 != null) {
					T1Dt1 = jdbcTemplate.query(
							"select * from BRRS_M_DEP3_DETAILTABLE where REPORT_LABEL =? and REPORT_ADDL_CRITERIA_1=? AND REPORT_DATE=?",
							new Object[] { reportLable, reportAddlCriteria_1, parsedDate },
							new M_DEP3_Detail_EntityRowMapper());
				} else {
					T1Dt1 = jdbcTemplate.query("select * from BRRS_M_DEP3_DETAILTABLE where REPORT_DATE = ?",
							new Object[] { parsedDate }, new M_DEP3_Detail_EntityRowMapper());
					totalPages = jdbcTemplate.queryForObject(
							"select count(*) from BRRS_M_DEP3_DETAILTABLE where REPORT_DATE = ?",
							new Object[] { parsedDate }, Integer.class);
					mv.addObject("pagination", "YES");

				}

				mv.addObject("reportdetails", T1Dt1);
				mv.addObject("reportmaster12", T1Dt1);

				System.out.println("LISTCOUNT: " + (T1Dt1 != null ? T1Dt1.size() : 0));
			}
		} catch (ParseException e) {
			e.printStackTrace();
			mv.addObject("errorMessage", "Invalid date format: " + todate);
		} catch (Exception e) {
			e.printStackTrace();
			mv.addObject("errorMessage", "Unexpected error: " + e.getMessage());
		}

		mv.setViewName("BRRS/M_DEP3");
		mv.addObject("displaymode", "Details");
		mv.addObject("currentPage", currentPage);
		System.out.println("totalPages: " + (int) Math.ceil((double) totalPages / 100));
		mv.addObject("totalPages", (int) Math.ceil((double) totalPages / 100));
		mv.addObject("reportsflag", "reportsflag");
		mv.addObject("menu", reportId);
		return mv;
	}

	@Transactional
	public void updateReport(M_DEP3_Summary_Entity updatedEntity) {
		System.out.println("Came to services1");
		System.out.println("Report Date: " + updatedEntity.getReportDate());

		// 🔹 JdbcTemplate lookup with date truncation
		String selectSql = "SELECT * FROM BRRS_M_DEP3_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?)";

		List<M_DEP3_Summary_Entity> list = jdbcTemplate.query(selectSql,
				new BeanPropertyRowMapper<>(M_DEP3_Summary_Entity.class), updatedEntity.getReportDate());

		M_DEP3_Summary_Entity existing;

		if (list.isEmpty()) {
			existing = new M_DEP3_Summary_Entity();
			existing.setReportDate(updatedEntity.getReportDate());
			System.out.println("⚠️ No existing record found — creating new record");
		} else {
			existing = list.get(0);
			System.out.println("Updating existing record");
		}

		// 🔹 Audit copy: Create clone of original DB state before altering any
		// attributes
		M_DEP3_Summary_Entity oldcopy = new M_DEP3_Summary_Entity();
		BeanUtils.copyProperties(existing, oldcopy);

		try {
			// ✅ Loop for table 2 fields (Rows 28 to 34)
			int[] rows = { 28, 29, 30, 31, 32, 33, 34 };
			for (int i : rows) {
				String prefix = "R" + i + "_";
				String[] fields = { "import", "investment", "other", "residents", "non_residents" };

				for (String field : fields) {
					String getterName = "get" + prefix + field;
					String setterName = "set" + prefix + field;

					try {
						Method getter = M_DEP3_Summary_Entity.class.getMethod(getterName);
						Method setter = M_DEP3_Summary_Entity.class.getMethod(setterName, getter.getReturnType());

						Object newValue = getter.invoke(updatedEntity);
						Object existingValue = getter.invoke(existing);

						// --- Normalize state differences to keep audit log payload minimal ---
						String currentValStr = (existingValue == null) ? "" : existingValue.toString().trim();
						String newValStr = (newValue == null) ? "" : newValue.toString().trim();

						if (currentValStr.equals(newValStr)) {
							continue;
						}

						setter.invoke(existing, newValue);
					} catch (NoSuchMethodException e) {
						System.out.println("Missing method: " + getterName);
					}
				}
			}

			// ✅ Loop for exchange rate fields (Row 16 only - rows 11 to 15 are derived by
			// BRRS_M_DEP3_SUMMARY_PROCEDURE: Mid from MCBL, Buy/Sell = Mid -/+ monthly spread)
			int[] rows1 = { 16 };
			for (int i : rows1) {
				String prefix = "R" + i + "_";
				String[] fields = { "ex_rate_buy", "ex_rate_mid", "ex_rate_sell" };

				for (String field : fields) {
					String getterName = "get" + prefix + field;
					String setterName = "set" + prefix + field;

					try {
						Method getter = M_DEP3_Summary_Entity.class.getMethod(getterName);
						Method setter = M_DEP3_Summary_Entity.class.getMethod(setterName, getter.getReturnType());

						Object newValue = getter.invoke(updatedEntity);
						Object existingValue = getter.invoke(existing);

						String currentValStr = (existingValue == null) ? "" : existingValue.toString().trim();
						String newValStr = (newValue == null) ? "" : newValue.toString().trim();

						if (currentValStr.equals(newValStr)) {
							continue;
						}

						setter.invoke(existing, newValue);
					} catch (NoSuchMethodException e) {
						System.out.println("Missing method: " + getterName);
					}
				}
			}

			// ✅ Loop for notice/deposit fields (Rows 11 to 16, and 18)
			int[] rows2 = { 11, 12, 13, 14, 15, 16, 18 };
			for (int i : rows2) {
				String prefix = "R" + i + "_";
				String[] fields = { "notice_0to31", "notice_32to88", "cer_of_depo" };

				for (String field : fields) {
					String getterName = "get" + prefix + field;
					String setterName = "set" + prefix + field;

					try {
						Method getter = M_DEP3_Summary_Entity.class.getMethod(getterName);
						Method setter = M_DEP3_Summary_Entity.class.getMethod(setterName, getter.getReturnType());

						Object newValue = getter.invoke(updatedEntity);
						Object existingValue = getter.invoke(existing);

						String currentValStr = (existingValue == null) ? "" : existingValue.toString().trim();
						String newValStr = (newValue == null) ? "" : newValue.toString().trim();

						if (currentValStr.equals(newValStr)) {
							continue;
						}

						setter.invoke(existing, newValue);
					} catch (NoSuchMethodException e) {
						System.out.println("Missing method: " + getterName);
					}
				}
			}

		} catch (Exception e) {
			throw new RuntimeException("Error while updating report fields", e);
		}

		// 🔹 Evaluate audit changes
		String changes = auditService.getChanges(oldcopy, existing);
		System.out.println("M_DEP3 Changes Length = " + (changes != null ? changes.length() : 0));

		// 🔹 Set Maker-Checker Flags
		existing.setEntity_flg("Y");
		existing.setModify_flg("Y");
		existing.setDel_flg("N");

		// 🔹 Save into MOD Summary Table for Checker Approval
		saveModSummaryEntity(existing);
		System.out.println("✔ Record saved into BRRS_M_DEP3_MOD_SUMMARYTABLE for Checker Approval");

		// 🔹 Log Audit Trail if changes exist
		if (changes != null && !changes.isEmpty()) {
			auditService.compareEntitiesmanual(oldcopy, existing, updatedEntity.getReportDate().toString(),
					"M_DEP3 Summary Screen", "BRRS_M_DEP3_MOD_SUMMARYTABLE");
		}

		// 🔹 Post-Commit Transaction Synchronization to execute Stored Procedure
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				try {
					String formattedDate = new SimpleDateFormat("dd-MM-yyyy").format(updatedEntity.getReportDate());

					logger.info("Transaction committed — calling BRRS_M_DEP3_SUMMARY_PROCEDURE({})", formattedDate);

					jdbcTemplate.update("BEGIN BRRS_M_DEP3_SUMMARY_PROCEDURE(?); END;", formattedDate);

					logger.info("BRRS_M_DEP3_SUMMARY_PROCEDURE executed successfully after commit.");
				} catch (Exception e) {
					logger.error("Procedure execution failed", e);
					throw new RuntimeException("Procedure execution failed", e);
				}
			}
		});
	}

	public void saveModSummaryEntity(M_DEP3_Summary_Entity entity) {
		NamedParameterJdbcTemplate namedParamJdbc = new NamedParameterJdbcTemplate(jdbcTemplate);

		// 🔹 1. Check if record already exists for this report date
		String checkSql = "SELECT COUNT(*) FROM BRRS_M_DEP3_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(:reportDate)";
		MapSqlParameterSource checkParams = new MapSqlParameterSource("reportDate", entity.getReportDate());
		Integer count = namedParamJdbc.queryForObject(checkSql, checkParams, Integer.class);

		// 🔹 2. Build parameter map for all fields
		MapSqlParameterSource params = new MapSqlParameterSource().addValue("reportDate", entity.getReportDate())
				// Exchange Rates (11-16)
				.addValue("r11_ex_rate_buy", entity.getR11_ex_rate_buy())
				.addValue("r11_ex_rate_mid", entity.getR11_ex_rate_mid())
				.addValue("r11_ex_rate_sell", entity.getR11_ex_rate_sell())
				.addValue("r12_ex_rate_buy", entity.getR12_ex_rate_buy())
				.addValue("r12_ex_rate_mid", entity.getR12_ex_rate_mid())
				.addValue("r12_ex_rate_sell", entity.getR12_ex_rate_sell())
				.addValue("r13_ex_rate_buy", entity.getR13_ex_rate_buy())
				.addValue("r13_ex_rate_mid", entity.getR13_ex_rate_mid())
				.addValue("r13_ex_rate_sell", entity.getR13_ex_rate_sell())
				.addValue("r14_ex_rate_buy", entity.getR14_ex_rate_buy())
				.addValue("r14_ex_rate_mid", entity.getR14_ex_rate_mid())
				.addValue("r14_ex_rate_sell", entity.getR14_ex_rate_sell())
				.addValue("r15_ex_rate_buy", entity.getR15_ex_rate_buy())
				.addValue("r15_ex_rate_mid", entity.getR15_ex_rate_mid())
				.addValue("r15_ex_rate_sell", entity.getR15_ex_rate_sell())
				.addValue("r16_ex_rate_buy", entity.getR16_ex_rate_buy())
				.addValue("r16_ex_rate_mid", entity.getR16_ex_rate_mid())
				.addValue("r16_ex_rate_sell", entity.getR16_ex_rate_sell())
				// Notice & Deposits (11-16, 18)
				.addValue("r11_notice_0to31", entity.getR11_notice_0to31())
				.addValue("r11_notice_32to88", entity.getR11_notice_32to88())
				.addValue("r11_cer_of_depo", entity.getR11_cer_of_depo())
				.addValue("r12_notice_0to31", entity.getR12_notice_0to31())
				.addValue("r12_notice_32to88", entity.getR12_notice_32to88())
				.addValue("r12_cer_of_depo", entity.getR12_cer_of_depo())
				.addValue("r13_notice_0to31", entity.getR13_notice_0to31())
				.addValue("r13_notice_32to88", entity.getR13_notice_32to88())
				.addValue("r13_cer_of_depo", entity.getR13_cer_of_depo())
				.addValue("r14_notice_0to31", entity.getR14_notice_0to31())
				.addValue("r14_notice_32to88", entity.getR14_notice_32to88())
				.addValue("r14_cer_of_depo", entity.getR14_cer_of_depo())
				.addValue("r15_notice_0to31", entity.getR15_notice_0to31())
				.addValue("r15_notice_32to88", entity.getR15_notice_32to88())
				.addValue("r15_cer_of_depo", entity.getR15_cer_of_depo())
				.addValue("r16_notice_0to31", entity.getR16_notice_0to31())
				.addValue("r16_notice_32to88", entity.getR16_notice_32to88())
				.addValue("r16_cer_of_depo", entity.getR16_cer_of_depo())
				.addValue("r18_notice_0to31", entity.getR18_notice_0to31())
				.addValue("r18_notice_32to88", entity.getR18_notice_32to88())
				.addValue("r18_cer_of_depo", entity.getR18_cer_of_depo())
				// Table 2 fields (28-34)
				.addValue("r28_import", entity.getR28_import()).addValue("r28_investment", entity.getR28_investment())
				.addValue("r28_other", entity.getR28_other()).addValue("r28_residents", entity.getR28_residents())
				.addValue("r28_non_residents", entity.getR28_non_residents())
				.addValue("r29_import", entity.getR29_import()).addValue("r29_investment", entity.getR29_investment())
				.addValue("r29_other", entity.getR29_other()).addValue("r29_residents", entity.getR29_residents())
				.addValue("r29_non_residents", entity.getR29_non_residents())
				.addValue("r30_import", entity.getR30_import()).addValue("r30_investment", entity.getR30_investment())
				.addValue("r30_other", entity.getR30_other()).addValue("r30_residents", entity.getR30_residents())
				.addValue("r30_non_residents", entity.getR30_non_residents())
				.addValue("r31_import", entity.getR31_import()).addValue("r31_investment", entity.getR31_investment())
				.addValue("r31_other", entity.getR31_other()).addValue("r31_residents", entity.getR31_residents())
				.addValue("r31_non_residents", entity.getR31_non_residents())
				.addValue("r32_import", entity.getR32_import()).addValue("r32_investment", entity.getR32_investment())
				.addValue("r32_other", entity.getR32_other()).addValue("r32_residents", entity.getR32_residents())
				.addValue("r32_non_residents", entity.getR32_non_residents())
				.addValue("r33_import", entity.getR33_import()).addValue("r33_investment", entity.getR33_investment())
				.addValue("r33_other", entity.getR33_other()).addValue("r33_residents", entity.getR33_residents())
				.addValue("r33_non_residents", entity.getR33_non_residents())
				.addValue("r34_import", entity.getR34_import()).addValue("r34_investment", entity.getR34_investment())
				.addValue("r34_other", entity.getR34_other()).addValue("r34_residents", entity.getR34_residents())
				.addValue("r34_non_residents", entity.getR34_non_residents())
				// Flags
				.addValue("entity_flg", entity.getEntity_flg()).addValue("modify_flg", entity.getModify_flg())
				.addValue("del_flg", entity.getDel_flg());

		if (count != null && count > 0) {
			// 🔹 3. UPDATE existing record
			String updateSql = "UPDATE BRRS_M_DEP3_MOD_SUMMARYTABLE SET "
					+ "R11_EX_RATE_BUY = :r11_ex_rate_buy, R11_EX_RATE_MID = :r11_ex_rate_mid, R11_EX_RATE_SELL = :r11_ex_rate_sell, "
					+ "R12_EX_RATE_BUY = :r12_ex_rate_buy, R12_EX_RATE_MID = :r12_ex_rate_mid, R12_EX_RATE_SELL = :r12_ex_rate_sell, "
					+ "R13_EX_RATE_BUY = :r13_ex_rate_buy, R13_EX_RATE_MID = :r13_ex_rate_mid, R13_EX_RATE_SELL = :r13_ex_rate_sell, "
					+ "R14_EX_RATE_BUY = :r14_ex_rate_buy, R14_EX_RATE_MID = :r14_ex_rate_mid, R14_EX_RATE_SELL = :r14_ex_rate_sell, "
					+ "R15_EX_RATE_BUY = :r15_ex_rate_buy, R15_EX_RATE_MID = :r15_ex_rate_mid, R15_EX_RATE_SELL = :r15_ex_rate_sell, "
					+ "R16_EX_RATE_BUY = :r16_ex_rate_buy, R16_EX_RATE_MID = :r16_ex_rate_mid, R16_EX_RATE_SELL = :r16_ex_rate_sell, "
					+ "R11_NOTICE_0TO31 = :r11_notice_0to31, R11_NOTICE_32TO88 = :r11_notice_32to88, R11_CER_OF_DEPO = :r11_cer_of_depo, "
					+ "R12_NOTICE_0TO31 = :r12_notice_0to31, R12_NOTICE_32TO88 = :r12_notice_32to88, R12_CER_OF_DEPO = :r12_cer_of_depo, "
					+ "R13_NOTICE_0TO31 = :r13_notice_0to31, R13_NOTICE_32TO88 = :r13_notice_32to88, R13_CER_OF_DEPO = :r13_cer_of_depo, "
					+ "R14_NOTICE_0TO31 = :r14_notice_0to31, R14_NOTICE_32TO88 = :r14_notice_32to88, R14_CER_OF_DEPO = :r14_cer_of_depo, "
					+ "R15_NOTICE_0TO31 = :r15_notice_0to31, R15_NOTICE_32TO88 = :r15_notice_32to88, R15_CER_OF_DEPO = :r15_cer_of_depo, "
					+ "R16_NOTICE_0TO31 = :r16_notice_0to31, R16_NOTICE_32TO88 = :r16_notice_32to88, R16_CER_OF_DEPO = :r16_cer_of_depo, "
					+ "R18_NOTICE_0TO31 = :r18_notice_0to31, R18_NOTICE_32TO88 = :r18_notice_32to88, R18_CER_OF_DEPO = :r18_cer_of_depo, "
					+ "R28_IMPORT = :r28_import, R28_INVESTMENT = :r28_investment, R28_OTHER = :r28_other, R28_RESIDENTS = :r28_residents, R28_NON_RESIDENTS = :r28_non_residents, "
					+ "R29_IMPORT = :r29_import, R29_INVESTMENT = :r29_investment, R29_OTHER = :r29_other, R29_RESIDENTS = :r29_residents, R29_NON_RESIDENTS = :r29_non_residents, "
					+ "R30_IMPORT = :r30_import, R30_INVESTMENT = :r30_investment, R30_OTHER = :r30_other, R30_RESIDENTS = :r30_residents, R30_NON_RESIDENTS = :r30_non_residents, "
					+ "R31_IMPORT = :r31_import, R31_INVESTMENT = :r31_investment, R31_OTHER = :r31_other, R31_RESIDENTS = :r31_residents, R31_NON_RESIDENTS = :r31_non_residents, "
					+ "R32_IMPORT = :r32_import, R32_INVESTMENT = :r32_investment, R32_OTHER = :r32_other, R32_RESIDENTS = :r32_residents, R32_NON_RESIDENTS = :r32_non_residents, "
					+ "R33_IMPORT = :r33_import, R33_INVESTMENT = :r33_investment, R33_OTHER = :r33_other, R33_RESIDENTS = :r33_residents, R33_NON_RESIDENTS = :r33_non_residents, "
					+ "R34_IMPORT = :r34_import, R34_INVESTMENT = :r34_investment, R34_OTHER = :r34_other, R34_RESIDENTS = :r34_residents, R34_NON_RESIDENTS = :r34_non_residents, "
					+ "ENTITY_FLG = :entity_flg, MODIFY_FLG = :modify_flg, DEL_FLG = :del_flg "
					+ "WHERE TRUNC(REPORT_DATE) = TRUNC(:reportDate)";

			namedParamJdbc.update(updateSql, params);

		} else {
			// 🔹 4. INSERT new record
			String insertSql = "INSERT INTO BRRS_M_DEP3_MOD_SUMMARYTABLE (" + "REPORT_DATE, "
					+ "R11_EX_RATE_BUY, R11_EX_RATE_MID, R11_EX_RATE_SELL, "
					+ "R12_EX_RATE_BUY, R12_EX_RATE_MID, R12_EX_RATE_SELL, "
					+ "R13_EX_RATE_BUY, R13_EX_RATE_MID, R13_EX_RATE_SELL, "
					+ "R14_EX_RATE_BUY, R14_EX_RATE_MID, R14_EX_RATE_SELL, "
					+ "R15_EX_RATE_BUY, R15_EX_RATE_MID, R15_EX_RATE_SELL, "
					+ "R16_EX_RATE_BUY, R16_EX_RATE_MID, R16_EX_RATE_SELL, "
					+ "R11_NOTICE_0TO31, R11_NOTICE_32TO88, R11_CER_OF_DEPO, "
					+ "R12_NOTICE_0TO31, R12_NOTICE_32TO88, R12_CER_OF_DEPO, "
					+ "R13_NOTICE_0TO31, R13_NOTICE_32TO88, R13_CER_OF_DEPO, "
					+ "R14_NOTICE_0TO31, R14_NOTICE_32TO88, R14_CER_OF_DEPO, "
					+ "R15_NOTICE_0TO31, R15_NOTICE_32TO88, R15_CER_OF_DEPO, "
					+ "R16_NOTICE_0TO31, R16_NOTICE_32TO88, R16_CER_OF_DEPO, "
					+ "R18_NOTICE_0TO31, R18_NOTICE_32TO88, R18_CER_OF_DEPO, "
					+ "R28_IMPORT, R28_INVESTMENT, R28_OTHER, R28_RESIDENTS, R28_NON_RESIDENTS, "
					+ "R29_IMPORT, R29_INVESTMENT, R29_OTHER, R29_RESIDENTS, R29_NON_RESIDENTS, "
					+ "R30_IMPORT, R30_INVESTMENT, R30_OTHER, R30_RESIDENTS, R30_NON_RESIDENTS, "
					+ "R31_IMPORT, R31_INVESTMENT, R31_OTHER, R31_RESIDENTS, R31_NON_RESIDENTS, "
					+ "R32_IMPORT, R32_INVESTMENT, R32_OTHER, R32_RESIDENTS, R32_NON_RESIDENTS, "
					+ "R33_IMPORT, R33_INVESTMENT, R33_OTHER, R33_RESIDENTS, R33_NON_RESIDENTS, "
					+ "R34_IMPORT, R34_INVESTMENT, R34_OTHER, R34_RESIDENTS, R34_NON_RESIDENTS, "
					+ "ENTITY_FLG, MODIFY_FLG, DEL_FLG) VALUES (" + ":reportDate, "
					+ ":r11_ex_rate_buy, :r11_ex_rate_mid, :r11_ex_rate_sell, "
					+ ":r12_ex_rate_buy, :r12_ex_rate_mid, :r12_ex_rate_sell, "
					+ ":r13_ex_rate_buy, :r13_ex_rate_mid, :r13_ex_rate_sell, "
					+ ":r14_ex_rate_buy, :r14_ex_rate_mid, :r14_ex_rate_sell, "
					+ ":r15_ex_rate_buy, :r15_ex_rate_mid, :r15_ex_rate_sell, "
					+ ":r16_ex_rate_buy, :r16_ex_rate_mid, :r16_ex_rate_sell, "
					+ ":r11_notice_0to31, :r11_notice_32to88, :r11_cer_of_depo, "
					+ ":r12_notice_0to31, :r12_notice_32to88, :r12_cer_of_depo, "
					+ ":r13_notice_0to31, :r13_notice_32to88, :r13_cer_of_depo, "
					+ ":r14_notice_0to31, :r14_notice_32to88, :r14_cer_of_depo, "
					+ ":r15_notice_0to31, :r15_notice_32to88, :r15_cer_of_depo, "
					+ ":r16_notice_0to31, :r16_notice_32to88, :r16_cer_of_depo, "
					+ ":r18_notice_0to31, :r18_notice_32to88, :r18_cer_of_depo, "
					+ ":r28_import, :r28_investment, :r28_other, :r28_residents, :r28_non_residents, "
					+ ":r29_import, :r29_investment, :r29_other, :r29_residents, :r29_non_residents, "
					+ ":r30_import, :r30_investment, :r30_other, :r30_residents, :r30_non_residents, "
					+ ":r31_import, :r31_investment, :r31_other, :r31_residents, :r31_non_residents, "
					+ ":r32_import, :r32_investment, :r32_other, :r32_residents, :r32_non_residents, "
					+ ":r33_import, :r33_investment, :r33_other, :r33_residents, :r33_non_residents, "
					+ ":r34_import, :r34_investment, :r34_other, :r34_residents, :r34_non_residents, "
					+ ":entity_flg, :modify_flg, :del_flg)";

			namedParamJdbc.update(insertSql, params);
		}
	}

	// ------------------------------
	// RESUBMISSION (entry: YES = Modify only, NO = Regenerate)
	// Mirrors the CA2 workflow:
	//   YES -> update the selected archival version in place (no new version)
	//   NO  -> stage the selected archival version into the live summary, apply the edits,
	//          restore the archival detail, run the summary procedure, then archive the
	//          result as a NEW version (MAX+1) with REPORT_RESUBDATE = SYSDATE and clean up
	//          the live tables. The old version is never overwritten.
	// Everything runs inside ONE transaction: the success response is returned only after the
	// new archival row exists, and any failure rolls everything back.
	// ------------------------------
	private static final String DEP3_LIVE_SUMMARY = "BRRS_M_DEP3_SUMMARYTABLE";
	private static final String DEP3_ARCH_SUMMARY = "BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY";
	private static final String DEP3_LIVE_DETAIL = "BRRS_M_DEP3_DETAILTABLE";
	private static final String DEP3_ARCH_DETAIL = "BRRS_M_DEP3_ARCHIVALTABLE_DETAIL";

	// Highest REPORT_VERSION of a reporting date. Every M_DEP3 version lives in the ARCHIVAL summary
	// table (there is no separate RESUB table). NULL versions (base rows) are ignored by MAX;
	// returns NULL when the date has no version yet.
	public BigDecimal getMaxVersionAcrossTables1(Date reportDate) {
		String sql = "SELECT MAX(REPORT_VERSION) FROM " + DEP3_ARCH_SUMMARY + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
		return jdbcTemplate.queryForObject(sql, BigDecimal.class, reportDate);
	}

	@Transactional
	public ResponseEntity<?> updateResubReport(M_DEP3_Summary_Entity updatedEntity, String version, String entry) {
		boolean procedureRan = false;
		try {
			if (updatedEntity == null || updatedEntity.getReportDate() == null) {
				return ResponseEntity.badRequest().body("Report date is required for resubmission.");
			}

			final Date reportDate = updatedEntity.getReportDate();
			final java.sql.Date sqlDate = new java.sql.Date(reportDate.getTime());
			final String formattedDate = new SimpleDateFormat("dd-MM-yyyy").format(reportDate);
			final boolean regenerate = "NO".equalsIgnoreCase(entry);

			// 0. Latest-version guard (backend enforcement of the Modify rule): lock the archival rows of this
			//    date so a concurrent modify / regenerate of the same date waits, then re-read the highest
			//    version. Only the highest version may be modified or regenerated, and the version the
			//    screen was opened on must be sent - it is never assumed to be the latest.
			jdbcTemplate.query("SELECT REPORT_DATE FROM " + DEP3_ARCH_SUMMARY
					+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?) FOR UPDATE", (rs, rowNum) -> rs.getDate(1), sqlDate);

			final BigDecimal highestVersion = getMaxVersionAcrossTables1(sqlDate);
			if (highestVersion == null) {
				return ResponseEntity.status(HttpStatus.NOT_FOUND)
						.body("No archival record found for date " + formattedDate);
			}
			if (version == null || version.trim().isEmpty() || "null".equalsIgnoreCase(version.trim())) {
				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Report version is required.");
			}
			final BigDecimal requestedVersion;
			try {
				requestedVersion = new BigDecimal(version.trim());
			} catch (NumberFormatException nfe) {
				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid report version.");
			}
			if (requestedVersion.compareTo(highestVersion) != 0) {
				return ResponseEntity.status(HttpStatus.BAD_REQUEST)
						.body("Only the highest report version can be modified.");
			}

			// 1. Locate the archival version being resubmitted (fallback: latest version)
			BigDecimal srcVersion = null;
			if (version != null && !version.trim().isEmpty()) {
				srcVersion = new BigDecimal(version.trim());
			}
			List<M_DEP3_Archival_Summary_Entity> list = new ArrayList<>();
			if (srcVersion != null) {
				list = jdbcTemplate.query("SELECT * FROM " + DEP3_ARCH_SUMMARY
						+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND REPORT_VERSION = ?",
						new M_DEP3_Archival_Summary_EntityRowMapper(), sqlDate, srcVersion);
			}
			if (list.isEmpty()) {
				srcVersion = jdbcTemplate.queryForObject("SELECT NVL(MAX(REPORT_VERSION), 0) FROM " + DEP3_ARCH_SUMMARY
						+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", BigDecimal.class, sqlDate);
				list = jdbcTemplate.query("SELECT * FROM " + DEP3_ARCH_SUMMARY
						+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND REPORT_VERSION = ?",
						new M_DEP3_Archival_Summary_EntityRowMapper(), sqlDate, srcVersion);
			}
			if (list.isEmpty()) {
				return ResponseEntity.status(HttpStatus.NOT_FOUND)
						.body("No archival record found for date " + formattedDate);
			}

			M_DEP3_Archival_Summary_Entity existing = list.get(0);
			M_DEP3_Archival_Summary_Entity oldcopy = new M_DEP3_Archival_Summary_Entity();
			BeanUtils.copyProperties(existing, oldcopy);

			// 2. Editable cells (same cells as the Maker-Checker screen)
			List<String> props = new ArrayList<>();
			for (int i : new int[] { 16 }) {
				for (String f : new String[] { "ex_rate_buy", "ex_rate_mid", "ex_rate_sell" }) {
					props.add("R" + i + "_" + f);
				}
			}
			for (int i : new int[] { 11, 12, 13, 14, 15, 16, 18 }) {
				for (String f : new String[] { "notice_0to31", "notice_32to88", "cer_of_depo" }) {
					props.add("R" + i + "_" + f);
				}
			}
			for (int i : new int[] { 28, 29, 30, 31, 32, 33, 34 }) {
				for (String f : new String[] { "import", "investment", "other", "residents", "non_residents" }) {
					props.add("R" + i + "_" + f);
				}
			}

			// 3. Collect only the values that really changed (numeric compare: 13 == 13.0000)
			StringBuilder setBuilder = new StringBuilder();
			List<Object> editArgs = new ArrayList<>();
			for (String p : props) {
				try {
					Method getter = M_DEP3_Summary_Entity.class.getMethod("get" + p);
					Method archGetter = M_DEP3_Archival_Summary_Entity.class.getMethod("get" + p);
					Method archSetter = M_DEP3_Archival_Summary_Entity.class.getMethod("set" + p,
							archGetter.getReturnType());

					Object newValue = getter.invoke(updatedEntity);
					Object oldValue = archGetter.invoke(existing);
					if (newValue == null || dep3ValueEquals(oldValue, newValue)) {
						continue;
					}
					archSetter.invoke(existing, newValue);
					setBuilder.append(setBuilder.length() > 0 ? ", " : "").append(p.toUpperCase()).append(" = ?");
					editArgs.add(newValue);
				} catch (NoSuchMethodException e) {
					logger.warn("M_DEP3 resub: missing accessor for {}", p);
				}
			}
			final String editSetSql = setBuilder.toString();
			final boolean hasEdits = editSetSql.length() > 0;
			final String changes = hasEdits ? auditService.getChanges(oldcopy, existing) : null;

			// =====================================================
			// MODIFY ONLY: update the selected archival version in place
			// =====================================================
			if (!regenerate) {
				if (!hasEdits) {
					return ResponseEntity.ok("No changes were made.");
				}
				List<Object> args = new ArrayList<>(editArgs);
				args.add(sqlDate);
				args.add(srcVersion);
				jdbcTemplate.update("UPDATE " + DEP3_ARCH_SUMMARY + " SET " + editSetSql
						+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND REPORT_VERSION = ?", args.toArray());

				if (changes != null && !changes.isEmpty()) {
					auditService.compareEntitiesmanual(oldcopy, existing, reportDate.toString(),
							"M_DEP3 Resub Summary Screen", DEP3_ARCH_SUMMARY);
				}
				return ResponseEntity.ok("Record updated successfully!");
			}

			// =====================================================
			// REGENERATE: create a NEW archival version
			// =====================================================
			// a) Stage the selected archival version into the live summary table
			Set<String> archCols = getDep3TableColumns(DEP3_ARCH_SUMMARY);
			Set<String> liveCols = getDep3TableColumns(DEP3_LIVE_SUMMARY);
			List<String> stageCols = new ArrayList<>();
			for (String c : liveCols) {
				if (archCols.contains(c) && !"REPORT_RESUBDATE".equals(c)) {
					stageCols.add(c);
				}
			}
			String stageColsSql = String.join(", ", stageCols);

			jdbcTemplate.update("DELETE FROM " + DEP3_LIVE_SUMMARY + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", sqlDate);
			int staged = jdbcTemplate.update("INSERT INTO " + DEP3_LIVE_SUMMARY + " (" + stageColsSql + ") SELECT "
					+ stageColsSql + " FROM " + DEP3_ARCH_SUMMARY
					+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND REPORT_VERSION = ?", sqlDate, srcVersion);
			if (staged == 0) {
				throw new IllegalStateException("Unable to stage archival version " + srcVersion + " for " + formattedDate);
			}

			// b) Apply the edited values on the staged live row
			if (hasEdits) {
				List<Object> args = new ArrayList<>(editArgs);
				args.add(sqlDate);
				jdbcTemplate.update("UPDATE " + DEP3_LIVE_SUMMARY + " SET " + editSetSql
						+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", args.toArray());
				if (changes != null && !changes.isEmpty()) {
					auditService.compareEntitiesmanual(oldcopy, existing, reportDate.toString(),
							"M_DEP3 Resub Summary Screen", DEP3_ARCH_SUMMARY);
				}
			}

			// c) Restore archival detail rows into the live detail table
			transferDep3ArchivalDetailsToLive(sqlDate);

			// d) Normalise the date, then run the summary procedure.
			//    The procedure reads the manual cells (ex-rate buy/sell, notice, certificate, rows 28-34) from the
			//    LIVE summary row of this date, deletes it and re-inserts a rebuilt row (mid rate / totals are
			//    recalculated). So the staged + edited row from step a/b is exactly what it needs.
			jdbcTemplate.update("UPDATE " + DEP3_LIVE_SUMMARY
					+ " SET REPORT_DATE = TRUNC(REPORT_DATE) WHERE TRUNC(REPORT_DATE) = TRUNC(?)", sqlDate);

			// The procedure also runs: UPDATE ARCHIVALTABLE_SUMMARY SET REPORT_VERSION = '1' WHERE REPORT_DATE =
			// <previous month end>. That would collapse every resubmitted version of the previous month to 1.
			// Snapshot those rows first and restore their versions right after the call.
			List<java.util.Map<String, Object>> prevMonthVersions = jdbcTemplate.queryForList(
					"SELECT ROWIDTOCHAR(ROWID) AS RID, REPORT_VERSION FROM " + DEP3_ARCH_SUMMARY
							+ " WHERE TRUNC(REPORT_DATE) = LAST_DAY(ADD_MONTHS(TRUNC(?), -1))",
					sqlDate);

			procedureRan = true; // the procedure COMMITs internally (see catch block)
			logger.info("M_DEP3 resub regenerate — calling BRRS_M_DEP3_SUMMARY_PROCEDURE({})", formattedDate);
			jdbcTemplate.update("BEGIN BRRS_M_DEP3_SUMMARY_PROCEDURE(?); END;", formattedDate);

			for (java.util.Map<String, Object> row : prevMonthVersions) {
				jdbcTemplate.update("UPDATE " + DEP3_ARCH_SUMMARY + " SET REPORT_VERSION = ? WHERE ROWID = CHARTOROWID(?)",
						row.get("REPORT_VERSION"), row.get("RID"));
			}

			// e) Archive the regenerated summary as the NEXT version with REPORT_RESUBDATE = SYSDATE.
			//    The procedure's re-insert leaves REPORT_VERSION / frequency / code / desc / flags empty, so those
			//    metadata columns are carried over from the version being resubmitted (CA2 uses NVL defaults too).
			BigDecimal maxVersion = jdbcTemplate.queryForObject("SELECT NVL(MAX(REPORT_VERSION), 0) FROM "
					+ DEP3_ARCH_SUMMARY + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", BigDecimal.class, sqlDate);
			BigDecimal newVersion = (maxVersion == null ? BigDecimal.ZERO : maxVersion).add(BigDecimal.ONE);

			java.util.Map<String, Object> metaDefaults = new java.util.HashMap<>();
			metaDefaults.put("REPORT_FREQUENCY",
					existing.getReport_frequency() != null ? existing.getReport_frequency() : "MONTHLY");
			metaDefaults.put("REPORT_CODE", existing.getReport_code() != null ? existing.getReport_code() : "M_DEP3");
			metaDefaults.put("REPORT_DESC",
					existing.getReport_desc() != null ? existing.getReport_desc() : "Foreign Currency Deposits");
			metaDefaults.put("ENTITY_FLG", existing.getEntity_flg() != null ? existing.getEntity_flg() : "N");
			metaDefaults.put("MODIFY_FLG", existing.getModify_flg() != null ? existing.getModify_flg() : "N");
			metaDefaults.put("DEL_FLG", existing.getDel_flg() != null ? existing.getDel_flg() : "N");

			List<String> archiveCols = new ArrayList<>();
			for (String c : stageCols) {
				if (!"REPORT_DATE".equals(c) && !"REPORT_VERSION".equals(c)) {
					archiveCols.add(c);
				}
			}
			StringBuilder selectList = new StringBuilder();
			List<Object> insertArgs = new ArrayList<>();
			for (String c : archiveCols) {
				if (selectList.length() > 0) {
					selectList.append(", ");
				}
				if (metaDefaults.containsKey(c)) {
					selectList.append("NVL(").append(c).append(", ?)");
					insertArgs.add(metaDefaults.get(c));
				} else {
					selectList.append(c);
				}
			}
			insertArgs.add(newVersion);
			insertArgs.add(sqlDate);

			int archived = jdbcTemplate.update("INSERT INTO " + DEP3_ARCH_SUMMARY + " ("
					+ String.join(", ", archiveCols) + ", REPORT_DATE, REPORT_VERSION, REPORT_RESUBDATE) SELECT "
					+ selectList + ", TRUNC(REPORT_DATE), ?, SYSDATE FROM " + DEP3_LIVE_SUMMARY
					+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", insertArgs.toArray());
			if (archived == 0) {
				throw new IllegalStateException("Regenerated summary not found for " + formattedDate
						+ "; new version was not created.");
			}
			logger.info("M_DEP3 resub: archived {} row(s) as version {} for {}", archived, newVersion, formattedDate);

			// f) Clean up the temporary live rows
			jdbcTemplate.update("DELETE FROM " + DEP3_LIVE_DETAIL + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", sqlDate);
			jdbcTemplate.update("DELETE FROM " + DEP3_LIVE_SUMMARY + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", sqlDate);

			return ResponseEntity.ok("Record updated and Report Regenerated successfully");

		} catch (NumberFormatException e) {
			return ResponseEntity.badRequest().body("Invalid report version: " + version);
		} catch (Exception e) {
			logger.error("Error updating M_DEP3 resubmission", e);
			if (procedureRan && updatedEntity != null && updatedEntity.getReportDate() != null) {
				// BRRS_M_DEP3_SUMMARY_PROCEDURE COMMITs internally, so a rollback can no longer undo the staging.
				// Remove the temporary live rows instead (archival versions were never modified), and commit that.
				try {
					java.sql.Date d = new java.sql.Date(updatedEntity.getReportDate().getTime());
					jdbcTemplate.update("DELETE FROM " + DEP3_LIVE_DETAIL + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", d);
					jdbcTemplate.update("DELETE FROM " + DEP3_LIVE_SUMMARY + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", d);
				} catch (Exception cleanupEx) {
					logger.error("M_DEP3 resub cleanup failed", cleanupEx);
				}
			} else {
				// Nothing was committed yet: roll everything back (the exception is handled here, so mark it explicitly).
				try {
					TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
				} catch (Exception ignore) {
				}
			}
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission update failed: " + e.getMessage());
		}
	}

	private boolean dep3ValueEquals(Object a, Object b) {
		if (a == null && b == null) {
			return true;
		}
		if (a instanceof BigDecimal && b instanceof BigDecimal) {
			return ((BigDecimal) a).compareTo((BigDecimal) b) == 0;
		}
		String sa = (a == null) ? "" : a.toString().trim();
		String sb = (b == null) ? "" : b.toString().trim();
		return sa.equals(sb);
	}

	private Set<String> getDep3TableColumns(String table) {
		final Set<String> cols = new LinkedHashSet<>();
		jdbcTemplate.query("SELECT * FROM " + table + " WHERE 1=0", rs -> {
			ResultSetMetaData md = rs.getMetaData();
			for (int i = 1; i <= md.getColumnCount(); i++) {
				cols.add(md.getColumnName(i).toUpperCase());
			}
			return null;
		});
		return cols;
	}

	// Same behaviour as CA2.transferArchivalDetailsToLive: restore archival detail rows into the live
	// detail table so the summary procedure can rebuild from them.
	private void transferDep3ArchivalDetailsToLive(java.sql.Date sqlDate) {
		Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM " + DEP3_ARCH_DETAIL + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", Integer.class,
				sqlDate);
		if (count == null || count == 0) {
			logger.info("M_DEP3 resub: no archival detail rows for {}; skipping detail transfer", sqlDate);
			return;
		}
		Set<String> archCols = getDep3TableColumns(DEP3_ARCH_DETAIL);
		Set<String> liveCols = getDep3TableColumns(DEP3_LIVE_DETAIL);
		List<String> common = new ArrayList<>();
		for (String c : archCols) {
			if (liveCols.contains(c) && !"SNO".equals(c)) {
				common.add(c);
			}
		}
		if (common.isEmpty()) {
			return;
		}
		jdbcTemplate.update("DELETE FROM " + DEP3_LIVE_DETAIL + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)", sqlDate);
		String cols = String.join(", ", common);
		String sql = liveCols.contains("SNO")
				? "INSERT INTO " + DEP3_LIVE_DETAIL + " (SNO, " + cols + ") SELECT ROWNUM AS SNO, " + cols + " FROM "
						+ DEP3_ARCH_DETAIL + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)"
				: "INSERT INTO " + DEP3_LIVE_DETAIL + " (" + cols + ") SELECT " + cols + " FROM " + DEP3_ARCH_DETAIL
						+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
		int rows = jdbcTemplate.update(sql, sqlDate);
		jdbcTemplate.update("UPDATE " + DEP3_LIVE_DETAIL
				+ " SET REPORT_DATE = TRUNC(REPORT_DATE) WHERE TRUNC(REPORT_DATE) = TRUNC(?)", sqlDate);
		logger.info("M_DEP3 resub: {} detail row(s) restored from archival", rows);
	}

	@Transactional
	public void approveReport(Date reportDate) {
		M_DEP3_Summary_Entity modRecord = jdbcTemplate.queryForObject(
				"SELECT * FROM BRRS_M_DEP3_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE)=TRUNC(?) AND MODIFY_FLG='Y'",
				new BeanPropertyRowMapper<>(M_DEP3_Summary_Entity.class), reportDate);

		// Copy/Merge MOD values to live SUMMARY table
		saveModSummaryEntity(modRecord);

		// Mark modified flag as 'N' (Approved) in the mod table
		jdbcTemplate.update("UPDATE BRRS_M_DEP3_MOD_SUMMARYTABLE SET MODIFY_FLG='N' WHERE TRUNC(REPORT_DATE)=TRUNC(?)",
				reportDate);

		String formattedDate = new SimpleDateFormat("dd-MM-yyyy").format(reportDate);

		// Run procedure after approval
		jdbcTemplate.update("BEGIN BRRS_M_DEP3_SUMMARY_PROCEDURE(?); END;", formattedDate);

		System.out.println("M_DEP3 Checker Approved Successfully");
	}

	// ------------------------------
	// EXPORT DETAILS TO EXCEL
	// ------------------------------
	public byte[] getM_DEP3DetailExcel(String filename, String fromdate, String todate, String currency, String dtltype,
			String type, String version) {
		try {
			logger.info("Generating Excel for M_DEP3 Details...");
			System.out.println("came to Detail download service");

			if (type.equals("ARCHIVAL") & version != null) {
				byte[] ARCHIVALreport = getDetailExcelARCHIVAL(filename, fromdate, todate, currency, dtltype, type,
						version);
				return ARCHIVALreport;
			}

			XSSFWorkbook workbook = new XSSFWorkbook();
			XSSFSheet sheet = workbook.createSheet("M_DEP3Detail");

//Common border style
			BorderStyle border = BorderStyle.THIN;

//Header style (left aligned)
			CellStyle headerStyle = workbook.createCellStyle();
			Font headerFont = workbook.createFont();
			headerFont.setBold(true);
			headerFont.setFontHeightInPoints((short) 10);
			headerStyle.setFont(headerFont);
			headerStyle.setAlignment(HorizontalAlignment.LEFT);
			headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			headerStyle.setBorderTop(border);
			headerStyle.setBorderBottom(border);
			headerStyle.setBorderLeft(border);
			headerStyle.setBorderRight(border);

//Right-aligned header style for ACCT BALANCE
			CellStyle rightAlignedHeaderStyle = workbook.createCellStyle();
			rightAlignedHeaderStyle.cloneStyleFrom(headerStyle);
			rightAlignedHeaderStyle.setAlignment(HorizontalAlignment.RIGHT);

//Default data style (left aligned)
			CellStyle dataStyle = workbook.createCellStyle();
			dataStyle.setAlignment(HorizontalAlignment.LEFT);
			dataStyle.setBorderTop(border);
			dataStyle.setBorderBottom(border);
			dataStyle.setBorderLeft(border);
			dataStyle.setBorderRight(border);

//ACCT BALANCE style (right aligned with thousand separator)
			CellStyle balanceStyle = workbook.createCellStyle();
			balanceStyle.setAlignment(HorizontalAlignment.RIGHT);
			balanceStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0"));
			balanceStyle.setBorderTop(border);
			balanceStyle.setBorderBottom(border);
			balanceStyle.setBorderLeft(border);
			balanceStyle.setBorderRight(border);

//Header row
			String[] headers = { "CUST ID", "ACCT NO", "ACCT NAME", "ACCT BALANCE IN PULA", "REPORT LABEL",
					"REPORT ADDL CRITERIA1", "REPORT_DATE" };

			XSSFRow headerRow = sheet.createRow(0);
			for (int i = 0; i < headers.length; i++) {
				Cell cell = headerRow.createCell(i);
				cell.setCellValue(headers[i]);

				if (i == 3) { // ACCT BALANCE
					cell.setCellStyle(rightAlignedHeaderStyle);
				} else {
					cell.setCellStyle(headerStyle);
				}

				sheet.setColumnWidth(i, 5000);
			}

//Get data
			Date parsedToDate = new SimpleDateFormat("dd/MM/yyyy").parse(todate);
			List<M_DEP3_Detail_Entity> reportData = jdbcTemplate.query(
					"select * from BRRS_M_DEP3_DETAILTABLE where REPORT_DATE = ?", new Object[] { parsedToDate },
					new M_DEP3_Detail_EntityRowMapper());

			if (reportData != null && !reportData.isEmpty()) {
				int rowIndex = 1;
				for (M_DEP3_Detail_Entity item : reportData) {
					XSSFRow row = sheet.createRow(rowIndex++);

					row.createCell(0).setCellValue(item.getCustId());
					row.createCell(1).setCellValue(item.getAcctNumber());
					row.createCell(2).setCellValue(item.getAcctName());

//ACCT BALANCE (right aligned, 3 decimal places)
					Cell balanceCell = row.createCell(3);
					if (item.getAcctBalanceInpula() != null) {
						balanceCell.setCellValue(item.getAcctBalanceInpula().doubleValue());
					} else {
						balanceCell.setCellValue(0);
					}
					balanceCell.setCellStyle(balanceStyle);

					row.createCell(4).setCellValue(item.getReportLabel());
					row.createCell(5).setCellValue(item.getReportAddlCriteria1());
					row.createCell(6)
							.setCellValue(item.getReportDate() != null
									? new SimpleDateFormat("dd-MM-yyyy").format(item.getReportDate())
									: "");

					// Apply data style for all other cells
					for (int j = 0; j < 7; j++) {
						if (j != 3) {
							row.getCell(j).setCellStyle(dataStyle);
						}
					}
				}
			} else {
				logger.info("No data found for M_DEP3 — only header will be written.");
			}

//Write to byte[]
			ByteArrayOutputStream bos = new ByteArrayOutputStream();
			workbook.write(bos);
			workbook.close();

			logger.info("Excel generation completed with {} row(s).", reportData != null ? reportData.size() : 0);
			return bos.toByteArray();

		} catch (Exception e) {
			logger.error("Error generating M_DEP3 Excel", e);
			return new byte[0];
		}
	}

	// ------------------------------
	// EXPORT ARCHIVAL DETAILS TO EXCEL
	// ------------------------------
	public byte[] getDetailExcelARCHIVAL(String filename, String fromdate, String todate, String currency,
			String dtltype, String type, String version) {
		try {
			logger.info("Generating Excel for BRRS_M_DEP3 ARCHIVAL Details...");
			System.out.println("came to Detail download service");
			if (type.equals("ARCHIVAL") & version != null) {

			}
			XSSFWorkbook workbook = new XSSFWorkbook();
			XSSFSheet sheet = workbook.createSheet("M_DEP3Detail");

// Common border style
			BorderStyle border = BorderStyle.THIN;

// Header style (left aligned)
			CellStyle headerStyle = workbook.createCellStyle();
			Font headerFont = workbook.createFont();
			headerFont.setBold(true);
			headerFont.setFontHeightInPoints((short) 10);
			headerStyle.setFont(headerFont);
			headerStyle.setAlignment(HorizontalAlignment.LEFT);
			headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
			headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			headerStyle.setBorderTop(border);
			headerStyle.setBorderBottom(border);
			headerStyle.setBorderLeft(border);
			headerStyle.setBorderRight(border);

// Right-aligned header style for ACCT BALANCE
			CellStyle rightAlignedHeaderStyle = workbook.createCellStyle();
			rightAlignedHeaderStyle.cloneStyleFrom(headerStyle);
			rightAlignedHeaderStyle.setAlignment(HorizontalAlignment.RIGHT);

// Default data style (left aligned)
			CellStyle dataStyle = workbook.createCellStyle();
			dataStyle.setAlignment(HorizontalAlignment.LEFT);
			dataStyle.setBorderTop(border);
			dataStyle.setBorderBottom(border);
			dataStyle.setBorderLeft(border);
			dataStyle.setBorderRight(border);

// ACCT BALANCE style (right aligned with 3 decimals)
			CellStyle balanceStyle = workbook.createCellStyle();
			balanceStyle.setAlignment(HorizontalAlignment.RIGHT);
			balanceStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0"));
			balanceStyle.setBorderTop(border);
			balanceStyle.setBorderBottom(border);
			balanceStyle.setBorderLeft(border);
			balanceStyle.setBorderRight(border);

// Header row
			String[] headers = { "CUST ID", "ACCT NO", "ACCT NAME", "ACCT BALANCE IN PULA", "REPORT LABEL",
					"REPORT ADDL CRITERIA", "REPORT_DATE" };

			XSSFRow headerRow = sheet.createRow(0);
			for (int i = 0; i < headers.length; i++) {
				Cell cell = headerRow.createCell(i);
				cell.setCellValue(headers[i]);

				if (i == 3) { // ACCT BALANCE
					cell.setCellStyle(rightAlignedHeaderStyle);
				} else {
					cell.setCellStyle(headerStyle);
				}

				sheet.setColumnWidth(i, 5000);
			}

// Get data
			Date parsedToDate = new SimpleDateFormat("dd/MM/yyyy").parse(todate);
			List<M_DEP3_Archival_Detail_Entity> reportData = jdbcTemplate.query(
					"select * from BRRS_M_DEP3_ARCHIVALTABLE_DETAIL where REPORT_DATE=? AND DATA_ENTRY_VERSION=?",
					new Object[] { parsedToDate, version }, new M_DEP3_Archival_Detail_EntityRowMapper());

			if (reportData != null && !reportData.isEmpty()) {
				int rowIndex = 1;
				for (M_DEP3_Archival_Detail_Entity item : reportData) {
					XSSFRow row = sheet.createRow(rowIndex++);

					row.createCell(0).setCellValue(item.getCustId());
					row.createCell(1).setCellValue(item.getAcctNumber());
					row.createCell(2).setCellValue(item.getAcctName());

// ACCT BALANCE (right aligned, 3 decimal places with comma separator)
					Cell balanceCell = row.createCell(3);

					if (item.getAcctBalanceInpula() != null) {
						balanceCell.setCellValue(item.getAcctBalanceInpula().doubleValue());
					} else {
						balanceCell.setCellValue(0);
					}

// Create style with thousand separator and decimal point
					DataFormat format = workbook.createDataFormat();

// Format: 1,234,567
					balanceStyle.setDataFormat(format.getFormat("#,##0"));

// Right alignment (optional)
					balanceStyle.setAlignment(HorizontalAlignment.RIGHT);

					balanceCell.setCellStyle(balanceStyle);

					row.createCell(4).setCellValue(item.getReportLabel());
					row.createCell(5).setCellValue(item.getReportAddlCriteria1());
					row.createCell(6)
							.setCellValue(item.getReportDate() != null
									? new SimpleDateFormat("dd-MM-yyyy").format(item.getReportDate())
									: "");

// Apply data style for all other cells
					for (int j = 0; j < 7; j++) {
						if (j != 3) {
							row.getCell(j).setCellStyle(dataStyle);
						}
					}
				}
			} else {
				logger.info("No data found for M_DEP3 — only header will be written.");
			}
// Write to byte[]
			ByteArrayOutputStream bos = new ByteArrayOutputStream();
			workbook.write(bos);
			workbook.close();

			logger.info("Excel generation completed with {} row(s).", reportData != null ? reportData.size() : 0);
			return bos.toByteArray();

		} catch (Exception e) {
			logger.error("Error generating M_DEP3 Excel", e);
			return new byte[0];
		}
	}

	@Autowired
	private JdbcTemplate jdbcTemplate;

	// ------------------------------
	// VIEW OR EDIT SINGLE RECORD PAGE
	// ------------------------------
	public ModelAndView getViewOrEditPage(String acctNo, String formMode) {
		ModelAndView mv = new ModelAndView("BRRS/M_DEP3"); // ✅ match the report name
		System.out.println("Hello");
		if (acctNo != null) {
			List<M_DEP3_Detail_Entity> detailsList = jdbcTemplate.query(
					"SELECT * FROM BRRS_M_DEP3_DETAILTABLE WHERE ACCT_NUMBER = ?", new Object[] { acctNo },
					new M_DEP3_Detail_EntityRowMapper());
			M_DEP3_Detail_Entity dep3Entity = detailsList.isEmpty() ? null : detailsList.get(0);
			if (dep3Entity != null && dep3Entity.getReportDate() != null) {
				String formattedDate = new SimpleDateFormat("dd/MM/yyyy").format(dep3Entity.getReportDate());
				mv.addObject("asondate", formattedDate);
			}
			mv.addObject("Data", dep3Entity);
		}

		mv.addObject("displaymode", "edit");
		mv.addObject("formmode", formMode != null ? formMode : "edit");
		return mv;
	}

	// ------------------------------
	// RETRIEVE DETAIL EDIT PAGE
	// ------------------------------
	public ModelAndView updateDetailEdit(String acctNo, String formMode) {
		ModelAndView mv = new ModelAndView("BRRS/M_DEP3"); // ✅ match the report name

		if (acctNo != null) {
			List<M_DEP3_Detail_Entity> detailsList = jdbcTemplate.query(
					"SELECT * FROM BRRS_M_DEP3_DETAILTABLE WHERE ACCT_NUMBER = ?", new Object[] { acctNo },
					new M_DEP3_Detail_EntityRowMapper());
			M_DEP3_Detail_Entity la1Entity = detailsList.isEmpty() ? null : detailsList.get(0);
			if (la1Entity != null && la1Entity.getReportDate() != null) {
				String formattedDate = new SimpleDateFormat("dd/MM/yyyy").format(la1Entity.getReportDate());
				mv.addObject("asondate", formattedDate);
				System.out.println(formattedDate);
			}
			mv.addObject("Data", la1Entity);
		}

		mv.addObject("displaymode", "edit");
		mv.addObject("formmode", formMode != null ? formMode : "edit");
		return mv;
	}

	@Transactional
	// ------------------------------
	// UPDATE SINGLE DETAIL RECORD
	// ------------------------------
	public ResponseEntity<?> updateDetailEdit(HttpServletRequest request) {
		try {
			String acctNo = request.getParameter("acctNumber");
			String provisionStr = request.getParameter("acctBalanceInpula");
			String acctName = request.getParameter("acctName");
			String reportDateStr = request.getParameter("reportDate");

			logger.info("Received update for ACCT_NO: {}", acctNo);

			List<M_DEP3_Detail_Entity> detailsList = jdbcTemplate.query(
					"SELECT * FROM BRRS_M_DEP3_DETAILTABLE WHERE ACCT_NUMBER = ?", new Object[] { acctNo },
					new M_DEP3_Detail_EntityRowMapper());
			M_DEP3_Detail_Entity existing = detailsList.isEmpty() ? null : detailsList.get(0);
			if (existing == null) {
				logger.warn("No record found for ACCT_NO: {}", acctNo);
				return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Record not found for update.");
			}

			boolean isChanged = false;

			if (acctName != null && !acctName.isEmpty()) {
				if (existing.getAcctName() == null || !existing.getAcctName().equals(acctName)) {
					existing.setAcctName(acctName);
					isChanged = true;
					logger.info("Account name updated to {}", acctName);
				}
			}

			if (provisionStr != null && !provisionStr.isEmpty()) {
				BigDecimal newProvision = new BigDecimal(provisionStr);
				if (existing.getAcctBalanceInpula() == null
						|| existing.getAcctBalanceInpula().compareTo(newProvision) != 0) {
					existing.setAcctBalanceInpula(newProvision);
					isChanged = true;
					logger.info("Balance updated to {}", newProvision);
				}
			}

			if (isChanged) {
				jdbcTemplate.update(
						"UPDATE BRRS_M_DEP3_DETAILTABLE SET ACCT_NAME = ?, ACCT_BALANCE_IN_PULA = ? WHERE ACCT_NUMBER = ?",
						existing.getAcctName(), existing.getAcctBalanceInpula(), existing.getAcctNumber());
				logger.info("Record updated successfully for account {}", acctNo);

				// Format date for procedure
				String formattedDate = new SimpleDateFormat("dd-MM-yyyy")
						.format(new SimpleDateFormat("yyyy-MM-dd").parse(reportDateStr));

				// Run summary procedure after commit
				TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
					@Override
					public void afterCommit() {
						try {
							logger.info("Transaction committed — calling BRRS_M_DEP3_SUMMARY_PROCEDURE({})",
									formattedDate);
							jdbcTemplate.update("BEGIN BRRS_M_DEP3_SUMMARY_PROCEDURE(?); END;", formattedDate);
							logger.info("Procedure executed successfully after commit.");
						} catch (Exception e) {
							logger.error("Error executing procedure after commit", e);
						}
					}
				});

				return ResponseEntity.ok("Record updated successfully!");
			} else {
				logger.info("No changes detected for ACCT_NO: {}", acctNo);
				return ResponseEntity.ok("No changes were made.");
			}

		} catch (Exception e) {
			logger.error("Error updating M_DEP3 record", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Error updating record: " + e.getMessage());
		}
	}

	// ------------------------------
	// GET RESUBMISSION DATA
	// ------------------------------
	// ------------------------------
	// M_DEP3 FCY SPREAD (Buy = Mid - spread, Sell = Mid + spread)
	// Table BRRS_M_DEP3_FCY_SPREAD (REPORT_DATE DATE, CCY VARCHAR2, SPREAD NUMBER), one row per
	// month-end date and currency. No row = spread not entered (procedure then reports Buy/Sell as 0).
	// ------------------------------
	private static final String DEP3_SPREAD_TABLE = "BRRS_M_DEP3_FCY_SPREAD";

	/** Currencies of M-DEP3 rows 11-15 in screen order. Codes match the procedure (EUR, not EURO). */
	public static final List<String> DEP3_SPREAD_CURRENCIES = Collections
			.unmodifiableList(Arrays.asList("USD", "ZAR", "GBP", "EUR", "AUD"));

	private static final BigDecimal DEP3_MAX_SPREAD = new BigDecimal("100");

	/** "yyyy-MM" from the month picker to the month-end date used as REPORT_DATE. */
	public java.sql.Date dep3SpreadMonthEnd(String month) {
		if (month == null || month.trim().isEmpty()) {
			throw new IllegalArgumentException("Month is required.");
		}
		try {
			return java.sql.Date.valueOf(java.time.YearMonth.parse(month.trim()).atEndOfMonth());
		} catch (java.time.format.DateTimeParseException e) {
			throw new IllegalArgumentException("Month must be in yyyy-MM format.");
		}
	}

	/** Spreads saved for the month; a currency never entered maps to null. */
	public Map<String, BigDecimal> getDep3Spreads(java.sql.Date reportDate) {
		Map<String, BigDecimal> result = new LinkedHashMap<>();
		for (String ccy : DEP3_SPREAD_CURRENCIES) {
			result.put(ccy, null);
		}
		jdbcTemplate.query("SELECT CCY, SPREAD FROM " + DEP3_SPREAD_TABLE + " WHERE TRUNC(REPORT_DATE) = TRUNC(?)",
				rs -> {
					String ccy = rs.getString("CCY");
					if (result.containsKey(ccy)) {
						result.put(ccy, rs.getBigDecimal("SPREAD"));
					}
				}, reportDate);
		return result;
	}

	/** Saves typed spreads (currency -> text). Blank text removes that currency's saved spread. */
	@Transactional
	public int saveDep3Spreads(java.sql.Date reportDate, Map<String, String> spreads, String userId) {

		// 1. Validate everything first so nothing is half-saved
		Map<String, BigDecimal> parsed = new LinkedHashMap<>();
		for (String ccy : DEP3_SPREAD_CURRENCIES) {
			String raw = spreads.get(ccy);
			if (raw == null || raw.trim().isEmpty()) {
				parsed.put(ccy, null);
				continue;
			}
			BigDecimal value;
			try {
				value = new BigDecimal(raw.trim().replace(",", ""));
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Spread for " + ccy + " is not a valid number.");
			}
			if (value.signum() < 0) {
				throw new IllegalArgumentException("Spread for " + ccy + " cannot be negative.");
			}
			if (value.compareTo(DEP3_MAX_SPREAD) > 0) {
				throw new IllegalArgumentException("Spread for " + ccy + " is unrealistically large: " + value);
			}
			if (value.stripTrailingZeros().scale() > 4) {
				throw new IllegalArgumentException("Spread for " + ccy + " can have at most 4 decimals.");
			}
			parsed.put(ccy, value.setScale(4, BigDecimal.ROUND_HALF_UP));
		}

		// 2. Save (MERGE) or clear (DELETE) one row per currency
		int changed = 0;
		for (Map.Entry<String, BigDecimal> e : parsed.entrySet()) {
			if (e.getValue() == null) {
				changed += jdbcTemplate.update("DELETE FROM " + DEP3_SPREAD_TABLE
						+ " WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND CCY = ?", reportDate, e.getKey());
			} else {
				changed += jdbcTemplate.update("MERGE INTO " + DEP3_SPREAD_TABLE + " T "
						+ "USING (SELECT ? AS REPORT_DATE, ? AS CCY, ? AS SPREAD FROM DUAL) S "
						+ "ON (TRUNC(T.REPORT_DATE) = TRUNC(S.REPORT_DATE) AND T.CCY = S.CCY) "
						+ "WHEN MATCHED THEN UPDATE SET T.SPREAD = S.SPREAD "
						+ "WHEN NOT MATCHED THEN INSERT (REPORT_DATE, CCY, SPREAD) "
						+ "VALUES (S.REPORT_DATE, S.CCY, S.SPREAD)", reportDate, e.getKey(), e.getValue());
			}
		}
		logger.info("M_DEP3 spread saved by {} for {}: {}", userId, reportDate, parsed);
		return changed;
	}

	public List<Object[]> getM_DEP3Resub() {
		List<Object[]> resubList = new ArrayList<>();
		try {
			List<M_DEP3_Archival_Summary_Entity> latestArchivalList = jdbcTemplate.query(
					"SELECT * FROM BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY WHERE REPORT_VERSION IS NOT NULL ORDER BY REPORT_DATE DESC, REPORT_VERSION DESC",
					new M_DEP3_Archival_Summary_EntityRowMapper());

			if (latestArchivalList != null && !latestArchivalList.isEmpty()) {
				for (M_DEP3_Archival_Summary_Entity entity : latestArchivalList) {
					resubList.add(new Object[] { entity.getReportDate(), entity.getReportVersion(),
							entity.getReportResubDate() });
				}
				System.out.println("Fetched " + resubList.size() + " record(s)");
			} else {
				System.out.println("No archival data found.");
			}

		} catch (Exception e) {
			System.err.println("Error fetching M_DEP3 Resub data: " + e.getMessage());
			e.printStackTrace();
		}
		return resubList;
	}

//	// Archival View
	// ------------------------------
	// GET ARCHIVAL LIST DATA
	// ------------------------------
	public List<Object[]> getM_DEP3Archival() {
		List<Object[]> archivalList = new ArrayList<>();

		try {
			List<M_DEP3_Archival_Summary_Entity> repoData = jdbcTemplate.query(
					"SELECT * FROM BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY WHERE REPORT_VERSION IS NOT NULL ORDER BY REPORT_DATE DESC, REPORT_VERSION DESC",
					new M_DEP3_Archival_Summary_EntityRowMapper());

			if (repoData != null && !repoData.isEmpty()) {
				for (M_DEP3_Archival_Summary_Entity entity : repoData) {
					Object[] row = new Object[] { entity.getReportDate(), entity.getReportVersion(),
							entity.getReportResubDate() };
					archivalList.add(row);
				}

				System.out.println("Fetched " + archivalList.size() + " archival records");
				M_DEP3_Archival_Summary_Entity first = repoData.get(0);
				System.out.println("Latest archival version: " + first.getReportVersion());
			} else {
				System.out.println("No archival data found.");
			}

		} catch (Exception e) {
			System.err.println("Error fetching  M_DEP3  Archival data: " + e.getMessage());
			e.printStackTrace();
		}

		return archivalList;
	}
	// DOWNLOAD

	// Normal format Excel

	// ------------------------------
	// EXPORT SUMMARY TO EXCEL
	// ------------------------------
	public byte[] BRRS_M_DEP3Excel(String filename, String reportId, String fromdate, String todate, String currency,
			String dtltype, String type, String format, BigDecimal version) throws Exception {
		logger.info("Service: Starting Excel generation process in memory.");

		System.out.println("======= VIEW SCREEN =======");
		System.out.println("TYPE      : " + type);
		System.out.println("FORMAT      : " + format);
		System.out.println("DTLTYPE   : " + dtltype);
		System.out.println("DATE      : " + dateformat.parse(todate));
		System.out.println("VERSION   : " + version);
		System.out.println("==========================");

		// ARCHIVAL check
		if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {
			try {
				// Redirecting to Archival
				return getExcelM_DEP3ARCHIVAL(filename, reportId, fromdate, todate, currency, dtltype, type, format,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
//		} else if ("RESUB".equalsIgnoreCase(type) && version != null) {
//			logger.info("Service: Generating RESUB report for version {}", version);
//
//			try {
//				// ✅ Redirecting to Resub Excel
//				return BRRS_M_DEP3ResubExcel(filename, reportId, fromdate, todate, currency, dtltype, type, format,
//						version);
//
//			} catch (ParseException e) {
//				logger.error("Invalid report date format: {}", fromdate, e);
//				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
//			}
		} else {

			if ("email".equalsIgnoreCase(format) && version == null) {
				logger.info("Got format as Email");
				logger.info("Service: Generating Email report for version {}", version);
				return BRRS_M_DEP3EmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type, version);
			} else {

				// Fetch data

				List<M_DEP3_Summary_Entity> dataList = jdbcTemplate.query(
						"SELECT * FROM BRRS_M_DEP3_SUMMARYTABLE WHERE REPORT_DATE = ?",
						new Object[] { dateformat.parse(todate) }, new M_DEP3_Summary_EntityRowMapper());

				if (dataList.isEmpty()) {
					logger.warn("Service: No data found for BRRS_M_DEP3 report. Returning empty result.");
					return new byte[0];
				}

				String templateDir = env.getProperty("output.exportpathtemp");
				String templateFileName = filename;
				System.out.println(filename);
				Path templatePath = Paths.get(templateDir, templateFileName);
				System.out.println(templatePath);

				logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

				if (!Files.exists(templatePath)) {
					// This specific exception will be caught by the controller.
					throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
				}
				if (!Files.isReadable(templatePath)) {
					// A specific exception for permission errors.
					throw new SecurityException("Template file exists but is not readable (check permissions): "
							+ templatePath.toAbsolutePath());
				}

				// This try-with-resources block is perfect. It guarantees all resources are
				// closed automatically.
				try (InputStream templateInputStream = Files.newInputStream(templatePath);
						Workbook workbook = WorkbookFactory.create(templateInputStream);
						ByteArrayOutputStream out = new ByteArrayOutputStream()) {

					Sheet sheet = workbook.getSheetAt(0);

					// --- Style Definitions ---
					CreationHelper createHelper = workbook.getCreationHelper();

					CellStyle dateStyle = workbook.createCellStyle();
					dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
					dateStyle.setBorderBottom(BorderStyle.THIN);
					dateStyle.setBorderTop(BorderStyle.THIN);
					dateStyle.setBorderLeft(BorderStyle.THIN);
					dateStyle.setBorderRight(BorderStyle.THIN);

					CellStyle textStyle = workbook.createCellStyle();
					textStyle.setBorderBottom(BorderStyle.THIN);
					textStyle.setBorderTop(BorderStyle.THIN);
					textStyle.setBorderLeft(BorderStyle.THIN);
					textStyle.setBorderRight(BorderStyle.THIN);

					// Create the font
					Font font = workbook.createFont();
					font.setFontHeightInPoints((short) 8); // size 8
					font.setFontName("Arial");

					CellStyle numberStyle = workbook.createCellStyle();
					// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
					numberStyle.setBorderBottom(BorderStyle.THIN);
					numberStyle.setBorderTop(BorderStyle.THIN);
					numberStyle.setBorderLeft(BorderStyle.THIN);
					numberStyle.setBorderRight(BorderStyle.THIN);
					numberStyle.setFont(font);
					// Exchange rates (Buy / Mid / Sell) are shown to 4 decimals
					CellStyle rateStyle = workbook.createCellStyle();
					rateStyle.cloneStyleFrom(numberStyle);
					rateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("0.0000"));
					// NORMAL
// --- End of Style Definitions ---
					int startRow = 6;

					if (!dataList.isEmpty()) {
						for (int i = 0; i < dataList.size(); i++) {

							M_DEP3_Summary_Entity record = dataList.get(i);
							System.out.println("rownumber=" + startRow + i);
							Row row = sheet.getRow(startRow + i);
							if (row == null) {
								row = sheet.createRow(startRow + i);
							}
							Cell R12Cell = row.createCell(1);

							if (record.getReportDate() != null) {

								R12Cell.setCellValue(record.getReportDate());

								R12Cell.setCellStyle(dateStyle);

							} else {

								R12Cell.setCellValue("");

								R12Cell.setCellStyle(textStyle);
							}
							row = sheet.getRow(10);
							// R11 Col B

							Cell R11cell1 = row.createCell(1);
							if (record.getR11_ex_rate_buy() != null) {
								R11cell1.setCellValue(record.getR11_ex_rate_buy().doubleValue());
								R11cell1.setCellStyle(rateStyle);
							} else {
								R11cell1.setCellValue("");
								R11cell1.setCellStyle(textStyle);
							}

// R11 Col C
							Cell R11cell2 = row.createCell(2);
							if (record.getR11_ex_rate_mid() != null) {
								R11cell2.setCellValue(record.getR11_ex_rate_mid().doubleValue());
								R11cell2.setCellStyle(rateStyle);
							} else {
								R11cell2.setCellValue("");
								R11cell2.setCellStyle(textStyle);
							}

// R11 Col D
							Cell R11cell3 = row.createCell(3);
							if (record.getR11_ex_rate_sell() != null) {
								R11cell3.setCellValue(record.getR11_ex_rate_sell().doubleValue());
								R11cell3.setCellStyle(rateStyle);
							} else {
								R11cell3.setCellValue("");
								R11cell3.setCellStyle(textStyle);
							}

// R11 Col E
							Cell R11cell4 = row.createCell(4);
							if (record.getR11_current() != null) {
								R11cell4.setCellValue(record.getR11_current().doubleValue());
								R11cell4.setCellStyle(numberStyle);
							} else {
								R11cell4.setCellValue("");
								R11cell1.setCellStyle(textStyle);
							}

// R11 Col F
							Cell R11cell5 = row.createCell(5);
							if (record.getR11_call() != null) {
								R11cell5.setCellValue(record.getR11_call().doubleValue());
								R11cell5.setCellStyle(numberStyle);
							} else {
								R11cell5.setCellValue("");
								R11cell5.setCellStyle(textStyle);
							}

// R11 Col G
							Cell R11cell6 = row.createCell(6);
							if (record.getR11_savings() != null) {
								R11cell6.setCellValue(record.getR11_savings().doubleValue());
								R11cell6.setCellStyle(numberStyle);
							} else {
								R11cell6.setCellValue("");
								R11cell6.setCellStyle(textStyle);

							}

// R11 Col H
							Cell R11cell7 = row.createCell(7);
							if (record.getR11_notice_0to31() != null) {
								R11cell7.setCellValue(record.getR11_notice_0to31().doubleValue());
								R11cell7.setCellStyle(numberStyle);
							} else {
								R11cell7.setCellValue("");
								R11cell7.setCellStyle(textStyle);

							}

// R11 Col I
							Cell R11cell8 = row.createCell(8);
							if (record.getR11_notice_32to88() != null) {
								R11cell8.setCellValue(record.getR11_notice_32to88().doubleValue());
								R11cell8.setCellStyle(numberStyle);
							} else {
								R11cell8.setCellValue("");
								R11cell8.setCellStyle(textStyle);
							}

// R11 Col J
							Cell R11cell9 = row.createCell(9);
							if (record.getR11_fix_depo_91_day_depo() != null) {
								R11cell9.setCellValue(record.getR11_fix_depo_91_day_depo().doubleValue());
								R11cell9.setCellStyle(numberStyle);
							} else {
								R11cell9.setCellValue("");
								R11cell9.setCellStyle(textStyle);
							}

// R11 Col K
							Cell R11cell10 = row.createCell(10);
							if (record.getR11_fix_depo_1to2() != null) {
								R11cell10.setCellValue(record.getR11_fix_depo_1to2().doubleValue());
								R11cell10.setCellStyle(numberStyle);
							} else {
								R11cell10.setCellValue("");
								R11cell10.setCellStyle(textStyle);
							}

// R11 Col L
							Cell R11cell11 = row.createCell(11);
							if (record.getR11_fix_depo_4to6() != null) {
								R11cell11.setCellValue(record.getR11_fix_depo_4to6().doubleValue());
								R11cell11.setCellStyle(numberStyle);
							} else {
								R11cell11.setCellValue("");
								R11cell11.setCellStyle(textStyle);
							}

// R11 Col M
							Cell R11cell12 = row.createCell(12);
							if (record.getR11_fix_depo_7to12() != null) {
								R11cell12.setCellValue(record.getR11_fix_depo_7to12().doubleValue());
								R11cell12.setCellStyle(numberStyle);
							} else {
								R11cell12.setCellValue("");
								R11cell12.setCellStyle(textStyle);
							}

// R11 Col N
							Cell R11cell13 = row.createCell(13);
							if (record.getR11_fix_depo_13to18() != null) {
								R11cell13.setCellValue(record.getR11_fix_depo_13to18().doubleValue());
								R11cell13.setCellStyle(numberStyle);
							} else {
								R11cell13.setCellValue("");
								R11cell13.setCellStyle(textStyle);
							}

// R11 Col O
							Cell R11cell14 = row.createCell(14);
							if (record.getR11_fix_depo_19to24() != null) {
								R11cell14.setCellValue(record.getR11_fix_depo_19to24().doubleValue());
								R11cell14.setCellStyle(numberStyle);
							} else {
								R11cell14.setCellValue("");
								R11cell14.setCellStyle(textStyle);
							}

// R11 Col P
							Cell R11cell15 = row.createCell(15);
							if (record.getR11_fix_depo_over24() != null) {
								R11cell15.setCellValue(record.getR11_fix_depo_over24().doubleValue());
								R11cell15.setCellStyle(numberStyle);
							} else {
								R11cell15.setCellValue("");
								R11cell15.setCellStyle(textStyle);
							}

// R11 Col Q
							Cell R11cell16 = row.createCell(16);
							if (record.getR11_cer_of_depo() != null) {
								R11cell16.setCellValue(record.getR11_cer_of_depo().doubleValue());
								R11cell16.setCellStyle(numberStyle);
							} else {
								R11cell16.setCellValue("");
								R11cell16.setCellStyle(textStyle);

							}

// R11 Col S
							Cell R11cell18 = row.createCell(18);
							if (record.getR11_pula_equivalent() != null) {
								R11cell18.setCellValue(record.getR11_pula_equivalent().doubleValue());
								R11cell18.setCellStyle(numberStyle);
							} else {
								R11cell18.setCellValue("");
								R11cell18.setCellStyle(textStyle);
							}

// R11 Col T
//							Cell R11cell19 = row.createCell(19);
//							if (record.getR11_avg_pula_equivalent() != null) {
//								R11cell19.setCellValue(record.getR11_avg_pula_equivalent().doubleValue());
//								R11cell19.setCellStyle(numberStyle);
//							} else {
//								R11cell19.setCellValue("");
//								R11cell19.setCellStyle(textStyle);
//							}
							row = sheet.getRow(11);
// R12 Col B
							Cell R12cell1 = row.createCell(1);
							if (record.getR12_ex_rate_buy() != null) {
								R12cell1.setCellValue(record.getR12_ex_rate_buy().doubleValue());
								R12cell1.setCellStyle(rateStyle);
							} else {
								R12cell1.setCellValue("");
								R12cell1.setCellStyle(textStyle);
							}

// R12 Col C
							Cell R12cell2 = row.createCell(2);
							if (record.getR12_ex_rate_mid() != null) {
								R12cell2.setCellValue(record.getR12_ex_rate_mid().doubleValue());
								R12cell2.setCellStyle(rateStyle);
							} else {
								R12cell2.setCellValue("");
								R12cell2.setCellStyle(textStyle);
							}

// R12 Col D
							Cell R12cell3 = row.createCell(3);
							if (record.getR12_ex_rate_sell() != null) {
								R12cell3.setCellValue(record.getR12_ex_rate_sell().doubleValue());
								R12cell3.setCellStyle(rateStyle);
							} else {
								R12cell3.setCellValue("");
								R12cell3.setCellStyle(textStyle);
							}

// R12 Col E
							Cell R12cell4 = row.createCell(4);
							if (record.getR12_current() != null) {
								R12cell4.setCellValue(record.getR12_current().doubleValue());
								R12cell4.setCellStyle(numberStyle);
							} else {
								R12cell4.setCellValue("");
								R12cell1.setCellStyle(textStyle);
							}

// R12 Col F
							Cell R12cell5 = row.createCell(5);
							if (record.getR12_call() != null) {
								R12cell5.setCellValue(record.getR12_call().doubleValue());
								R12cell5.setCellStyle(numberStyle);
							} else {
								R12cell5.setCellValue("");
								R12cell5.setCellStyle(textStyle);
							}

// R12 Col G
							Cell R12cell6 = row.createCell(6);
							if (record.getR12_savings() != null) {
								R12cell6.setCellValue(record.getR12_savings().doubleValue());
								R12cell6.setCellStyle(numberStyle);
							} else {
								R12cell6.setCellValue("");
								R12cell6.setCellStyle(textStyle);

							}

// R12 Col H
							Cell R12cell7 = row.createCell(7);
							if (record.getR12_notice_0to31() != null) {
								R12cell7.setCellValue(record.getR12_notice_0to31().doubleValue());
								R12cell7.setCellStyle(numberStyle);
							} else {
								R12cell7.setCellValue("");
								R12cell7.setCellStyle(textStyle);

							}

// R12 Col I
							Cell R12cell8 = row.createCell(8);
							if (record.getR12_notice_32to88() != null) {
								R12cell8.setCellValue(record.getR12_notice_32to88().doubleValue());
								R12cell8.setCellStyle(numberStyle);
							} else {
								R12cell8.setCellValue("");
								R12cell8.setCellStyle(textStyle);
							}

// R12 Col J
							Cell R12cell9 = row.createCell(9);
							if (record.getR12_fix_depo_91_day_depo() != null) {
								R12cell9.setCellValue(record.getR12_fix_depo_91_day_depo().doubleValue());
								R12cell9.setCellStyle(numberStyle);
							} else {
								R12cell9.setCellValue("");
								R12cell9.setCellStyle(textStyle);
							}

// R12 Col K
							Cell R12cell10 = row.createCell(10);
							if (record.getR12_fix_depo_1to2() != null) {
								R12cell10.setCellValue(record.getR12_fix_depo_1to2().doubleValue());
								R12cell10.setCellStyle(numberStyle);
							} else {
								R12cell10.setCellValue("");
								R12cell10.setCellStyle(textStyle);
							}

// R12 Col L
							Cell R12cell11 = row.createCell(11);
							if (record.getR12_fix_depo_4to6() != null) {
								R12cell11.setCellValue(record.getR12_fix_depo_4to6().doubleValue());
								R12cell11.setCellStyle(numberStyle);
							} else {
								R12cell11.setCellValue("");
								R12cell11.setCellStyle(textStyle);
							}

// R12 Col M
							Cell R12cell12 = row.createCell(12);
							if (record.getR12_fix_depo_7to12() != null) {
								R12cell12.setCellValue(record.getR12_fix_depo_7to12().doubleValue());
								R12cell12.setCellStyle(numberStyle);
							} else {
								R12cell12.setCellValue("");
								R12cell12.setCellStyle(textStyle);
							}

// R12 Col N
							Cell R12cell13 = row.createCell(13);
							if (record.getR12_fix_depo_13to18() != null) {
								R12cell13.setCellValue(record.getR12_fix_depo_13to18().doubleValue());
								R12cell13.setCellStyle(numberStyle);
							} else {
								R12cell13.setCellValue("");
								R12cell13.setCellStyle(textStyle);
							}

// R12 Col O
							Cell R12cell14 = row.createCell(14);
							if (record.getR12_fix_depo_19to24() != null) {
								R12cell14.setCellValue(record.getR12_fix_depo_19to24().doubleValue());
								R12cell14.setCellStyle(numberStyle);
							} else {
								R12cell14.setCellValue("");
								R12cell14.setCellStyle(textStyle);
							}

// R12 Col P
							Cell R12cell15 = row.createCell(15);
							if (record.getR12_fix_depo_over24() != null) {
								R12cell15.setCellValue(record.getR12_fix_depo_over24().doubleValue());
								R12cell15.setCellStyle(numberStyle);
							} else {
								R12cell15.setCellValue("");
								R12cell15.setCellStyle(textStyle);
							}

// R12 Col Q
							Cell R12cell16 = row.createCell(16);
							if (record.getR12_cer_of_depo() != null) {
								R12cell16.setCellValue(record.getR12_cer_of_depo().doubleValue());
								R12cell16.setCellStyle(numberStyle);
							} else {
								R12cell16.setCellValue("");
								R12cell16.setCellStyle(textStyle);
							}

// R12 Col S
							Cell R12cell18 = row.createCell(18);
							if (record.getR12_pula_equivalent() != null) {
								R12cell18.setCellValue(record.getR12_pula_equivalent().doubleValue());
								R12cell18.setCellStyle(numberStyle);
							} else {
								R12cell18.setCellValue("");
								R12cell18.setCellStyle(textStyle);
							}

// R12 Col T
//							Cell R12cell19 = row.createCell(19);
//							if (record.getR12_avg_pula_equivalent() != null) {
//								R12cell19.setCellValue(record.getR12_avg_pula_equivalent().doubleValue());
//								R12cell19.setCellStyle(numberStyle);
//							} else {
//								R12cell19.setCellValue("");
//								R12cell19.setCellStyle(textStyle);
//							}

// R13 Col B
							row = sheet.getRow(12);
							Cell R13cell1 = row.createCell(1);
							if (record.getR13_ex_rate_buy() != null) {
								R13cell1.setCellValue(record.getR13_ex_rate_buy().doubleValue());
								R13cell1.setCellStyle(rateStyle);
							} else {
								R13cell1.setCellValue("");
								R13cell1.setCellStyle(textStyle);
							}

// R13 Col C
							Cell R13cell2 = row.createCell(2);
							if (record.getR13_ex_rate_mid() != null) {
								R13cell2.setCellValue(record.getR13_ex_rate_mid().doubleValue());
								R13cell2.setCellStyle(rateStyle);
							} else {
								R13cell2.setCellValue("");
								R13cell2.setCellStyle(textStyle);
							}

// R13 Col D
							Cell R13cell3 = row.createCell(3);
							if (record.getR13_ex_rate_sell() != null) {
								R13cell3.setCellValue(record.getR13_ex_rate_sell().doubleValue());
								R13cell3.setCellStyle(rateStyle);
							} else {
								R13cell3.setCellValue("");
								R13cell3.setCellStyle(textStyle);
							}

// R13 Col E
							Cell R13cell4 = row.createCell(4);
							if (record.getR13_current() != null) {
								R13cell4.setCellValue(record.getR13_current().doubleValue());
								R13cell4.setCellStyle(numberStyle);
							} else {
								R13cell4.setCellValue("");
								R13cell1.setCellStyle(textStyle);
							}

// R13 Col F
							Cell R13cell5 = row.createCell(5);
							if (record.getR13_call() != null) {
								R13cell5.setCellValue(record.getR13_call().doubleValue());
								R13cell5.setCellStyle(numberStyle);
							} else {
								R13cell5.setCellValue("");
								R13cell5.setCellStyle(textStyle);
							}

// R13 Col G
							Cell R13cell6 = row.createCell(6);
							if (record.getR13_savings() != null) {
								R13cell6.setCellValue(record.getR13_savings().doubleValue());
								R13cell6.setCellStyle(numberStyle);
							} else {
								R13cell6.setCellValue("");
								R13cell6.setCellStyle(textStyle);

							}

// R13 Col H
							Cell R13cell7 = row.createCell(7);
							if (record.getR13_notice_0to31() != null) {
								R13cell7.setCellValue(record.getR13_notice_0to31().doubleValue());
								R13cell7.setCellStyle(numberStyle);
							} else {
								R13cell7.setCellValue("");
								R13cell7.setCellStyle(textStyle);

							}

// R13 Col I
							Cell R13cell8 = row.createCell(8);
							if (record.getR13_notice_32to88() != null) {
								R13cell8.setCellValue(record.getR13_notice_32to88().doubleValue());
								R13cell8.setCellStyle(numberStyle);
							} else {
								R13cell8.setCellValue("");
								R13cell8.setCellStyle(textStyle);
							}

// R13 Col J
							Cell R13cell9 = row.createCell(9);
							if (record.getR13_fix_depo_91_day_depo() != null) {
								R13cell9.setCellValue(record.getR13_fix_depo_91_day_depo().doubleValue());
								R13cell9.setCellStyle(numberStyle);
							} else {
								R13cell9.setCellValue("");
								R13cell9.setCellStyle(textStyle);
							}

// R13 Col K
							Cell R13cell10 = row.createCell(10);
							if (record.getR13_fix_depo_1to2() != null) {
								R13cell10.setCellValue(record.getR13_fix_depo_1to2().doubleValue());
								R13cell10.setCellStyle(numberStyle);
							} else {
								R13cell10.setCellValue("");
								R13cell10.setCellStyle(textStyle);
							}

// R13 Col L
							Cell R13cell11 = row.createCell(11);
							if (record.getR13_fix_depo_4to6() != null) {
								R13cell11.setCellValue(record.getR13_fix_depo_4to6().doubleValue());
								R13cell11.setCellStyle(numberStyle);
							} else {
								R13cell11.setCellValue("");
								R13cell11.setCellStyle(textStyle);
							}

// R13 Col M
							Cell R13cell12 = row.createCell(12);
							if (record.getR13_fix_depo_7to12() != null) {
								R13cell12.setCellValue(record.getR13_fix_depo_7to12().doubleValue());
								R13cell12.setCellStyle(numberStyle);
							} else {
								R13cell12.setCellValue("");
								R13cell12.setCellStyle(textStyle);
							}

// R13 Col N
							Cell R13cell13 = row.createCell(13);
							if (record.getR13_fix_depo_13to18() != null) {
								R13cell13.setCellValue(record.getR13_fix_depo_13to18().doubleValue());
								R13cell13.setCellStyle(numberStyle);
							} else {
								R13cell13.setCellValue("");
								R13cell13.setCellStyle(textStyle);
							}

// R13 Col O
							Cell R13cell14 = row.createCell(14);
							if (record.getR13_fix_depo_19to24() != null) {
								R13cell14.setCellValue(record.getR13_fix_depo_19to24().doubleValue());
								R13cell14.setCellStyle(numberStyle);
							} else {
								R13cell14.setCellValue("");
								R13cell14.setCellStyle(textStyle);
							}

// R13 Col P
							Cell R13cell15 = row.createCell(15);
							if (record.getR13_fix_depo_over24() != null) {
								R13cell15.setCellValue(record.getR13_fix_depo_over24().doubleValue());
								R13cell15.setCellStyle(numberStyle);
							} else {
								R13cell15.setCellValue("");
								R13cell15.setCellStyle(textStyle);
							}

// R13 Col Q
							Cell R13cell16 = row.createCell(16);
							if (record.getR13_cer_of_depo() != null) {
								R13cell16.setCellValue(record.getR13_cer_of_depo().doubleValue());
								R13cell16.setCellStyle(numberStyle);
							} else {
								R13cell16.setCellValue("");
								R13cell16.setCellStyle(textStyle);
							}

// R13 Col S
							Cell R13cell18 = row.createCell(18);
							if (record.getR13_pula_equivalent() != null) {
								R13cell18.setCellValue(record.getR13_pula_equivalent().doubleValue());
								R13cell18.setCellStyle(numberStyle);
							} else {
								R13cell18.setCellValue("");
								R13cell18.setCellStyle(textStyle);
							}

// R13 Col T
//							Cell R13cell19 = row.createCell(19);
//							if (record.getR13_avg_pula_equivalent() != null) {
//								R13cell19.setCellValue(record.getR13_avg_pula_equivalent().doubleValue());
//								R13cell19.setCellStyle(numberStyle);
//							} else {
//								R13cell19.setCellValue("");
//								R13cell19.setCellStyle(textStyle);
//							}

// R14 Col B
							row = sheet.getRow(13);
							Cell R14cell1 = row.createCell(1);
							if (record.getR14_ex_rate_buy() != null) {
								R14cell1.setCellValue(record.getR14_ex_rate_buy().doubleValue());
								R14cell1.setCellStyle(rateStyle);
							} else {
								R14cell1.setCellValue("");
								R14cell1.setCellStyle(textStyle);
							}

// R14 Col C
							Cell R14cell2 = row.createCell(2);
							if (record.getR14_ex_rate_mid() != null) {
								R14cell2.setCellValue(record.getR14_ex_rate_mid().doubleValue());
								R14cell2.setCellStyle(rateStyle);
							} else {
								R14cell2.setCellValue("");
								R14cell2.setCellStyle(textStyle);
							}

// R14 Col D
							Cell R14cell3 = row.createCell(3);
							if (record.getR14_ex_rate_sell() != null) {
								R14cell3.setCellValue(record.getR14_ex_rate_sell().doubleValue());
								R14cell3.setCellStyle(rateStyle);
							} else {
								R14cell3.setCellValue("");
								R14cell3.setCellStyle(textStyle);
							}

// R14 Col E
							Cell R14cell4 = row.createCell(4);
							if (record.getR14_current() != null) {
								R14cell4.setCellValue(record.getR14_current().doubleValue());
								R14cell4.setCellStyle(numberStyle);
							} else {
								R14cell4.setCellValue("");
								R14cell1.setCellStyle(textStyle);
							}

// R14 Col F
							Cell R14cell5 = row.createCell(5);
							if (record.getR14_call() != null) {
								R14cell5.setCellValue(record.getR14_call().doubleValue());
								R14cell5.setCellStyle(numberStyle);
							} else {
								R14cell5.setCellValue("");
								R14cell5.setCellStyle(textStyle);
							}

// R14 Col G
							Cell R14cell6 = row.createCell(6);
							if (record.getR14_savings() != null) {
								R14cell6.setCellValue(record.getR14_savings().doubleValue());
								R14cell6.setCellStyle(numberStyle);
							} else {
								R14cell6.setCellValue("");
								R14cell6.setCellStyle(textStyle);

							}

// R14 Col H
							Cell R14cell7 = row.createCell(7);
							if (record.getR14_notice_0to31() != null) {
								R14cell7.setCellValue(record.getR14_notice_0to31().doubleValue());
								R14cell7.setCellStyle(numberStyle);
							} else {
								R14cell7.setCellValue("");
								R14cell7.setCellStyle(textStyle);

							}

// R14 Col I
							Cell R14cell8 = row.createCell(8);
							if (record.getR14_notice_32to88() != null) {
								R14cell8.setCellValue(record.getR14_notice_32to88().doubleValue());
								R14cell8.setCellStyle(numberStyle);
							} else {
								R14cell8.setCellValue("");
								R14cell8.setCellStyle(textStyle);
							}

// R14 Col J
							Cell R14cell9 = row.createCell(9);
							if (record.getR14_fix_depo_91_day_depo() != null) {
								R14cell9.setCellValue(record.getR14_fix_depo_91_day_depo().doubleValue());
								R14cell9.setCellStyle(numberStyle);
							} else {
								R14cell9.setCellValue("");
								R14cell9.setCellStyle(textStyle);
							}

// R14 Col K
							Cell R14cell10 = row.createCell(10);
							if (record.getR14_fix_depo_1to2() != null) {
								R14cell10.setCellValue(record.getR14_fix_depo_1to2().doubleValue());
								R14cell10.setCellStyle(numberStyle);
							} else {
								R14cell10.setCellValue("");
								R14cell10.setCellStyle(textStyle);
							}

// R14 Col L
							Cell R14cell11 = row.createCell(11);
							if (record.getR14_fix_depo_4to6() != null) {
								R14cell11.setCellValue(record.getR14_fix_depo_4to6().doubleValue());
								R14cell11.setCellStyle(numberStyle);
							} else {
								R14cell11.setCellValue("");
								R14cell11.setCellStyle(textStyle);
							}

// R14 Col M
							Cell R14cell12 = row.createCell(12);
							if (record.getR14_fix_depo_7to12() != null) {
								R14cell12.setCellValue(record.getR14_fix_depo_7to12().doubleValue());
								R14cell12.setCellStyle(numberStyle);
							} else {
								R14cell12.setCellValue("");
								R14cell12.setCellStyle(textStyle);
							}

// R14 Col N
							Cell R14cell13 = row.createCell(13);
							if (record.getR14_fix_depo_13to18() != null) {
								R14cell13.setCellValue(record.getR14_fix_depo_13to18().doubleValue());
								R14cell13.setCellStyle(numberStyle);
							} else {
								R14cell13.setCellValue("");
								R14cell13.setCellStyle(textStyle);
							}

// R14 Col O
							Cell R14cell14 = row.createCell(14);
							if (record.getR14_fix_depo_19to24() != null) {
								R14cell14.setCellValue(record.getR14_fix_depo_19to24().doubleValue());
								R14cell14.setCellStyle(numberStyle);
							} else {
								R14cell14.setCellValue("");
								R14cell14.setCellStyle(textStyle);
							}

// R14 Col P
							Cell R14cell15 = row.createCell(15);
							if (record.getR14_fix_depo_over24() != null) {
								R14cell15.setCellValue(record.getR14_fix_depo_over24().doubleValue());
								R14cell15.setCellStyle(numberStyle);
							} else {
								R14cell15.setCellValue("");
								R14cell15.setCellStyle(textStyle);
							}

// R14 Col Q
							Cell R14cell16 = row.createCell(16);
							if (record.getR14_cer_of_depo() != null) {
								R14cell16.setCellValue(record.getR14_cer_of_depo().doubleValue());
								R14cell16.setCellStyle(numberStyle);
							} else {
								R14cell16.setCellValue("");
								R14cell16.setCellStyle(textStyle);
							}

// R14 Col S
							Cell R14cell18 = row.createCell(18);
							if (record.getR14_pula_equivalent() != null) {
								R14cell18.setCellValue(record.getR14_pula_equivalent().doubleValue());
								R14cell18.setCellStyle(numberStyle);
							} else {
								R14cell18.setCellValue("");
								R14cell18.setCellStyle(textStyle);
							}

// R14 Col T
//							Cell R14cell19 = row.createCell(19);
//							if (record.getR14_avg_pula_equivalent() != null) {
//								R14cell19.setCellValue(record.getR14_avg_pula_equivalent().doubleValue());
//								R14cell19.setCellStyle(numberStyle);
//							} else {
//								R14cell19.setCellValue("");
//								R14cell19.setCellStyle(textStyle);
//							}

// R15 Col B
							row = sheet.getRow(14);
							Cell R15cell1 = row.createCell(1);
							if (record.getR15_ex_rate_buy() != null) {
								R15cell1.setCellValue(record.getR15_ex_rate_buy().doubleValue());
								R15cell1.setCellStyle(rateStyle);
							} else {
								R15cell1.setCellValue("");
								R15cell1.setCellStyle(textStyle);
							}

// R15 Col C
							Cell R15cell2 = row.createCell(2);
							if (record.getR15_ex_rate_mid() != null) {
								R15cell2.setCellValue(record.getR15_ex_rate_mid().doubleValue());
								R15cell2.setCellStyle(rateStyle);
							} else {
								R15cell2.setCellValue("");
								R15cell2.setCellStyle(textStyle);
							}

// R15 Col D
							Cell R15cell3 = row.createCell(3);
							if (record.getR15_ex_rate_sell() != null) {
								R15cell3.setCellValue(record.getR15_ex_rate_sell().doubleValue());
								R15cell3.setCellStyle(rateStyle);
							} else {
								R15cell3.setCellValue("");
								R15cell3.setCellStyle(textStyle);
							}

// R15 Col E
							Cell R15cell4 = row.createCell(4);
							if (record.getR15_current() != null) {
								R15cell4.setCellValue(record.getR15_current().doubleValue());
								R15cell4.setCellStyle(numberStyle);
							} else {
								R15cell4.setCellValue("");
								R15cell1.setCellStyle(textStyle);
							}

// R15 Col F
							Cell R15cell5 = row.createCell(5);
							if (record.getR15_call() != null) {
								R15cell5.setCellValue(record.getR15_call().doubleValue());
								R15cell5.setCellStyle(numberStyle);
							} else {
								R15cell5.setCellValue("");
								R15cell5.setCellStyle(textStyle);
							}

// R15 Col G
							Cell R15cell6 = row.createCell(6);
							if (record.getR15_savings() != null) {
								R15cell6.setCellValue(record.getR15_savings().doubleValue());
								R15cell6.setCellStyle(numberStyle);
							} else {
								R15cell6.setCellValue("");
								R15cell6.setCellStyle(textStyle);

							}

// R15 Col H
							Cell R15cell7 = row.createCell(7);
							if (record.getR15_notice_0to31() != null) {
								R15cell7.setCellValue(record.getR15_notice_0to31().doubleValue());
								R15cell7.setCellStyle(numberStyle);
							} else {
								R15cell7.setCellValue("");
								R15cell7.setCellStyle(textStyle);

							}

// R15 Col I
							Cell R15cell8 = row.createCell(8);
							if (record.getR15_notice_32to88() != null) {
								R15cell8.setCellValue(record.getR15_notice_32to88().doubleValue());
								R15cell8.setCellStyle(numberStyle);
							} else {
								R15cell8.setCellValue("");
								R15cell8.setCellStyle(textStyle);
							}

// R15 Col J
							Cell R15cell9 = row.createCell(9);
							if (record.getR15_fix_depo_91_day_depo() != null) {
								R15cell9.setCellValue(record.getR15_fix_depo_91_day_depo().doubleValue());
								R15cell9.setCellStyle(numberStyle);
							} else {
								R15cell9.setCellValue("");
								R15cell9.setCellStyle(textStyle);
							}

// R15 Col K
							Cell R15cell10 = row.createCell(10);
							if (record.getR15_fix_depo_1to2() != null) {
								R15cell10.setCellValue(record.getR15_fix_depo_1to2().doubleValue());
								R15cell10.setCellStyle(numberStyle);
							} else {
								R15cell10.setCellValue("");
								R15cell10.setCellStyle(textStyle);
							}

// R15 Col L
							Cell R15cell11 = row.createCell(11);
							if (record.getR15_fix_depo_4to6() != null) {
								R15cell11.setCellValue(record.getR15_fix_depo_4to6().doubleValue());
								R15cell11.setCellStyle(numberStyle);
							} else {
								R15cell11.setCellValue("");
								R15cell11.setCellStyle(textStyle);
							}

// R15 Col M
							Cell R15cell12 = row.createCell(12);
							if (record.getR15_fix_depo_7to12() != null) {
								R15cell12.setCellValue(record.getR15_fix_depo_7to12().doubleValue());
								R15cell12.setCellStyle(numberStyle);
							} else {
								R15cell12.setCellValue("");
								R15cell12.setCellStyle(textStyle);
							}

// R15 Col N
							Cell R15cell13 = row.createCell(13);
							if (record.getR15_fix_depo_13to18() != null) {
								R15cell13.setCellValue(record.getR15_fix_depo_13to18().doubleValue());
								R15cell13.setCellStyle(numberStyle);
							} else {
								R15cell13.setCellValue("");
								R15cell13.setCellStyle(textStyle);
							}

// R15 Col O
							Cell R15cell14 = row.createCell(14);
							if (record.getR15_fix_depo_19to24() != null) {
								R15cell14.setCellValue(record.getR15_fix_depo_19to24().doubleValue());
								R15cell14.setCellStyle(numberStyle);
							} else {
								R15cell14.setCellValue("");
								R15cell14.setCellStyle(textStyle);
							}

// R15 Col P
							Cell R15cell15 = row.createCell(15);
							if (record.getR15_fix_depo_over24() != null) {
								R15cell15.setCellValue(record.getR15_fix_depo_over24().doubleValue());
								R15cell15.setCellStyle(numberStyle);
							} else {
								R15cell15.setCellValue("");
								R15cell15.setCellStyle(textStyle);
							}

// R15 Col Q
							Cell R15cell16 = row.createCell(16);
							if (record.getR15_cer_of_depo() != null) {
								R15cell16.setCellValue(record.getR15_cer_of_depo().doubleValue());
								R15cell16.setCellStyle(numberStyle);
							} else {
								R15cell16.setCellValue("");
								R15cell16.setCellStyle(textStyle);
							}

// R15 Col S
							Cell R15cell18 = row.createCell(18);
							if (record.getR15_pula_equivalent() != null) {
								R15cell18.setCellValue(record.getR15_pula_equivalent().doubleValue());
								R15cell18.setCellStyle(numberStyle);
							} else {
								R15cell18.setCellValue("");
								R15cell18.setCellStyle(textStyle);
							}

// R15 Col T
//							Cell R15cell19 = row.createCell(19);
//							if (record.getR15_avg_pula_equivalent() != null) {
//								R15cell19.setCellValue(record.getR15_avg_pula_equivalent().doubleValue());
//								R15cell19.setCellStyle(numberStyle);
//							} else {
//								R15cell19.setCellValue("");
//								R15cell19.setCellStyle(textStyle);
//							}

// R16 Col B
							row = sheet.getRow(15);
							Cell R16cell1 = row.createCell(1);
							if (record.getR16_ex_rate_buy() != null) {
								R16cell1.setCellValue(record.getR16_ex_rate_buy().doubleValue());
								R16cell1.setCellStyle(rateStyle);
							} else {
								R16cell1.setCellValue("");
								R16cell1.setCellStyle(textStyle);
							}

// R16 Col C
							Cell R16cell2 = row.createCell(2);
							if (record.getR16_ex_rate_mid() != null) {
								R16cell2.setCellValue(record.getR16_ex_rate_mid().doubleValue());
								R16cell2.setCellStyle(rateStyle);
							} else {
								R16cell2.setCellValue("");
								R16cell2.setCellStyle(textStyle);
							}

// R16 Col D
							Cell R16cell3 = row.createCell(3);
							if (record.getR16_ex_rate_sell() != null) {
								R16cell3.setCellValue(record.getR16_ex_rate_sell().doubleValue());
								R16cell3.setCellStyle(rateStyle);
							} else {
								R16cell3.setCellValue("");
								R16cell3.setCellStyle(textStyle);
							}

// R16 Col E
							Cell R16cell4 = row.createCell(4);
							if (record.getR16_current() != null) {
								R16cell4.setCellValue(record.getR16_current().doubleValue());
								R16cell4.setCellStyle(numberStyle);
							} else {
								R16cell4.setCellValue("");
								R16cell1.setCellStyle(textStyle);
							}

// R16 Col F
							Cell R16cell5 = row.createCell(5);
							if (record.getR16_call() != null) {
								R16cell5.setCellValue(record.getR16_call().doubleValue());
								R16cell5.setCellStyle(numberStyle);
							} else {
								R16cell5.setCellValue("");
								R16cell5.setCellStyle(textStyle);
							}

// R16 Col G
							Cell R16cell6 = row.createCell(6);
							if (record.getR16_savings() != null) {
								R16cell6.setCellValue(record.getR16_savings().doubleValue());
								R16cell6.setCellStyle(numberStyle);
							} else {
								R16cell6.setCellValue("");
								R16cell6.setCellStyle(textStyle);

							}

// R16 Col H
							Cell R16cell7 = row.createCell(7);
							if (record.getR16_notice_0to31() != null) {
								R16cell7.setCellValue(record.getR16_notice_0to31().doubleValue());
								R16cell7.setCellStyle(numberStyle);
							} else {
								R16cell7.setCellValue("");
								R16cell7.setCellStyle(textStyle);

							}

// R16 Col I
							Cell R16cell8 = row.createCell(8);
							if (record.getR16_notice_32to88() != null) {
								R16cell8.setCellValue(record.getR16_notice_32to88().doubleValue());
								R16cell8.setCellStyle(numberStyle);
							} else {
								R16cell8.setCellValue("");
								R16cell8.setCellStyle(textStyle);
							}

// R16 Col J
							Cell R16cell9 = row.createCell(9);
							if (record.getR16_fix_depo_91_day_depo() != null) {
								R16cell9.setCellValue(record.getR16_fix_depo_91_day_depo().doubleValue());
								R16cell9.setCellStyle(numberStyle);
							} else {
								R16cell9.setCellValue("");
								R16cell9.setCellStyle(textStyle);
							}

// R16 Col K
							Cell R16cell10 = row.createCell(10);
							if (record.getR16_fix_depo_1to2() != null) {
								R16cell10.setCellValue(record.getR16_fix_depo_1to2().doubleValue());
								R16cell10.setCellStyle(numberStyle);
							} else {
								R16cell10.setCellValue("");
								R16cell10.setCellStyle(textStyle);
							}

// R16 Col L
							Cell R16cell11 = row.createCell(11);
							if (record.getR16_fix_depo_4to6() != null) {
								R16cell11.setCellValue(record.getR16_fix_depo_4to6().doubleValue());
								R16cell11.setCellStyle(numberStyle);
							} else {
								R16cell11.setCellValue("");
								R16cell11.setCellStyle(textStyle);
							}

// R16 Col M
							Cell R16cell12 = row.createCell(12);
							if (record.getR16_fix_depo_7to12() != null) {
								R16cell12.setCellValue(record.getR16_fix_depo_7to12().doubleValue());
								R16cell12.setCellStyle(numberStyle);
							} else {
								R16cell12.setCellValue("");
								R16cell12.setCellStyle(textStyle);
							}

// R16 Col N
							Cell R16cell13 = row.createCell(13);
							if (record.getR16_fix_depo_13to18() != null) {
								R16cell13.setCellValue(record.getR16_fix_depo_13to18().doubleValue());
								R16cell13.setCellStyle(numberStyle);
							} else {
								R16cell13.setCellValue("");
								R16cell13.setCellStyle(textStyle);
							}

// R16 Col O
							Cell R16cell14 = row.createCell(14);
							if (record.getR16_fix_depo_19to24() != null) {
								R16cell14.setCellValue(record.getR16_fix_depo_19to24().doubleValue());
								R16cell14.setCellStyle(numberStyle);
							} else {
								R16cell14.setCellValue("");
								R16cell14.setCellStyle(textStyle);
							}

// R16 Col P
							Cell R16cell15 = row.createCell(15);
							if (record.getR16_fix_depo_over24() != null) {
								R16cell15.setCellValue(record.getR16_fix_depo_over24().doubleValue());
								R16cell15.setCellStyle(numberStyle);
							} else {
								R16cell15.setCellValue("");
								R16cell15.setCellStyle(textStyle);

							}

// R16 Col Q
							Cell R16cell16 = row.createCell(16);
							if (record.getR16_cer_of_depo() != null) {
								R16cell16.setCellValue(record.getR16_cer_of_depo().doubleValue());
								R16cell16.setCellStyle(numberStyle);
							} else {
								R16cell16.setCellValue("");
								R16cell16.setCellStyle(textStyle);
							}

// R16 Col S
							Cell R16cell18 = row.createCell(18);
							if (record.getR16_pula_equivalent() != null) {
								R16cell18.setCellValue(record.getR16_pula_equivalent().doubleValue());
								R16cell18.setCellStyle(numberStyle);
							} else {
								R16cell18.setCellValue("");
								R16cell18.setCellStyle(textStyle);
							}

// R16 Col T
//							Cell R16cell19 = row.createCell(19);
//							if (record.getR16_avg_pula_equivalent() != null) {
//								R16cell19.setCellValue(record.getR16_avg_pula_equivalent().doubleValue());
//								R16cell19.setCellStyle(numberStyle);
//							} else {
//								R16cell19.setCellValue("");
//								R16cell19.setCellStyle(textStyle);
//							}

// R17 Col B
							row = sheet.getRow(16);
							Cell R17cell1 = row.createCell(1);
							if (record.getR17_ex_rate_buy() != null) {
								R17cell1.setCellValue(record.getR17_ex_rate_buy().doubleValue());
								R17cell1.setCellStyle(numberStyle);
							} else {
								R17cell1.setCellValue("");
								R17cell1.setCellStyle(textStyle);
							}

// R17 Col C
							Cell R17cell2 = row.createCell(2);
							if (record.getR17_ex_rate_mid() != null) {
								R17cell2.setCellValue(record.getR17_ex_rate_mid().doubleValue());
								R17cell2.setCellStyle(numberStyle);
							} else {
								R17cell2.setCellValue("");
								R17cell2.setCellStyle(textStyle);
							}

// R17 Col D
							Cell R17cell3 = row.createCell(3);
							if (record.getR17_ex_rate_sell() != null) {
								R17cell3.setCellValue(record.getR17_ex_rate_sell().doubleValue());
								R17cell3.setCellStyle(numberStyle);
							} else {
								R17cell3.setCellValue("");
								R17cell3.setCellStyle(textStyle);
							}

// R18 Col B
							row = sheet.getRow(17);
							Cell R18cell1 = row.createCell(1);
							if (record.getR18_ex_rate_buy() != null) {
								R18cell1.setCellValue(record.getR18_ex_rate_buy().doubleValue());
								R18cell1.setCellStyle(numberStyle);
							} else {
								R18cell1.setCellValue("");
								R18cell1.setCellStyle(textStyle);
							}

// R18 Col C
							Cell R18cell2 = row.createCell(2);
							if (record.getR18_ex_rate_mid() != null) {
								R18cell2.setCellValue(record.getR18_ex_rate_mid().doubleValue());
								R18cell2.setCellStyle(numberStyle);
							} else {
								R18cell2.setCellValue("");
								R18cell2.setCellStyle(textStyle);
							}

// R18 Col D
							Cell R18cell3 = row.createCell(3);
							if (record.getR18_ex_rate_sell() != null) {
								R18cell3.setCellValue(record.getR18_ex_rate_sell().doubleValue());
								R18cell3.setCellStyle(numberStyle);
							} else {
								R18cell3.setCellValue("");
								R18cell3.setCellStyle(textStyle);
							}

// R18 Col E
							Cell R18cell4 = row.createCell(4);
							if (record.getR18_current() != null) {
								R18cell4.setCellValue(record.getR18_current().doubleValue());
								R18cell4.setCellStyle(numberStyle);
							} else {
								R18cell4.setCellValue("");
								R18cell1.setCellStyle(textStyle);
							}

// R18 Col F
							Cell R18cell5 = row.createCell(5);
							if (record.getR18_call() != null) {
								R18cell5.setCellValue(record.getR18_call().doubleValue());
								R18cell5.setCellStyle(numberStyle);
							} else {
								R18cell5.setCellValue("");
								R18cell5.setCellStyle(textStyle);
							}

// R18 Col G
							Cell R18cell6 = row.createCell(6);
							if (record.getR18_savings() != null) {
								R18cell6.setCellValue(record.getR18_savings().doubleValue());
								R18cell6.setCellStyle(numberStyle);
							} else {
								R18cell6.setCellValue("");
								R18cell6.setCellStyle(textStyle);

							}

// R18 Col H
							Cell R18cell7 = row.createCell(7);
							if (record.getR18_notice_0to31() != null) {
								R18cell7.setCellValue(record.getR18_notice_0to31().doubleValue());
								R18cell7.setCellStyle(numberStyle);
							} else {
								R18cell7.setCellValue("");
								R18cell7.setCellStyle(textStyle);

							}

// R18 Col I
							Cell R18cell8 = row.createCell(8);
							if (record.getR18_notice_32to88() != null) {
								R18cell8.setCellValue(record.getR18_notice_32to88().doubleValue());
								R18cell8.setCellStyle(numberStyle);
							} else {
								R18cell8.setCellValue("");
								R18cell8.setCellStyle(textStyle);
							}

// R18 Col J
							Cell R18cell9 = row.createCell(9);
							if (record.getR18_fix_depo_91_day_depo() != null) {
								R18cell9.setCellValue(record.getR18_fix_depo_91_day_depo().doubleValue());
								R18cell9.setCellStyle(numberStyle);
							} else {
								R18cell9.setCellValue("");
								R18cell9.setCellStyle(textStyle);
							}

// R18 Col K
							Cell R18cell10 = row.createCell(10);
							if (record.getR18_fix_depo_1to2() != null) {
								R18cell10.setCellValue(record.getR18_fix_depo_1to2().doubleValue());
								R18cell10.setCellStyle(numberStyle);
							} else {
								R18cell10.setCellValue("");
								R18cell10.setCellStyle(textStyle);
							}

// R18 Col L
							Cell R18cell11 = row.createCell(11);
							if (record.getR18_fix_depo_4to6() != null) {
								R18cell11.setCellValue(record.getR18_fix_depo_4to6().doubleValue());
								R18cell11.setCellStyle(numberStyle);
							} else {
								R18cell11.setCellValue("");
								R18cell11.setCellStyle(textStyle);
							}

// R18 Col M
							Cell R18cell12 = row.createCell(12);
							if (record.getR18_fix_depo_7to12() != null) {
								R18cell12.setCellValue(record.getR18_fix_depo_7to12().doubleValue());
								R18cell12.setCellStyle(numberStyle);
							} else {
								R18cell12.setCellValue("");
								R18cell12.setCellStyle(textStyle);
							}

// R18 Col N
							Cell R18cell13 = row.createCell(13);
							if (record.getR18_fix_depo_13to18() != null) {
								R18cell13.setCellValue(record.getR18_fix_depo_13to18().doubleValue());
								R18cell13.setCellStyle(numberStyle);
							} else {
								R18cell13.setCellValue("");
								R18cell13.setCellStyle(textStyle);
							}

// R18 Col O
							Cell R18cell14 = row.createCell(14);
							if (record.getR18_fix_depo_19to24() != null) {
								R18cell14.setCellValue(record.getR18_fix_depo_19to24().doubleValue());
								R18cell14.setCellStyle(numberStyle);
							} else {
								R18cell14.setCellValue("");
								R18cell14.setCellStyle(textStyle);
							}

// R18 Col P
							Cell R18cell15 = row.createCell(15);
							if (record.getR18_fix_depo_over24() != null) {
								R18cell15.setCellValue(record.getR18_fix_depo_over24().doubleValue());
								R18cell15.setCellStyle(numberStyle);
							} else {
								R18cell15.setCellValue("");
								R18cell15.setCellStyle(textStyle);
							}

// R18 Col Q
							Cell R18cell16 = row.createCell(16);
							if (record.getR18_cer_of_depo() != null) {
								R18cell16.setCellValue(record.getR18_cer_of_depo().doubleValue());
								R18cell16.setCellStyle(numberStyle);
							} else {
								R18cell16.setCellValue("");
								R18cell16.setCellStyle(textStyle);
							}
// R18 Col R
							Cell R18cell17 = row.createCell(17);
							if (record.getR18_total() != null) {
								R18cell17.setCellValue(record.getR18_total().doubleValue());
								R18cell17.setCellStyle(numberStyle);
							} else {
								R18cell17.setCellValue("");
								R18cell17.setCellStyle(textStyle);
							}
// R18 Col S
							Cell R18cell18 = row.createCell(18);
							if (record.getR18_pula_equivalent() != null) {
								R18cell18.setCellValue(record.getR18_pula_equivalent().doubleValue());
								R18cell18.setCellStyle(numberStyle);
							} else {
								R18cell18.setCellValue("");
								R18cell18.setCellStyle(textStyle);
							}
// R18 Col S
//							Cell R18cell19 = row.createCell(19);
//							if (record.getR18_avg_pula_equivalent() != null) {
//								R18cell19.setCellValue(record.getR18_avg_pula_equivalent().doubleValue());
//								R18cell18.setCellStyle(numberStyle);
//							} else {
//								R18cell19.setCellValue("");
//								R18cell19.setCellStyle(textStyle);
//							}

//Entity 2
// R28 Col B
							row = sheet.getRow(27);
							Cell R28cell1 = row.createCell(1);
							if (record.getR28_import() != null) {
								R28cell1.setCellValue(record.getR28_import().doubleValue());
								R28cell1.setCellStyle(numberStyle);
							} else {
								R28cell1.setCellValue("");
								R28cell1.setCellStyle(textStyle);
							}
// R28 Col C
							Cell R28cell2 = row.createCell(2);
							if (record.getR28_investment() != null) {
								R28cell2.setCellValue(record.getR28_investment().doubleValue());
								R28cell2.setCellStyle(numberStyle);
							} else {
								R28cell2.setCellValue("");
								R28cell2.setCellStyle(textStyle);
							}
// R28 Col D
							Cell R28cell3 = row.createCell(3);
							if (record.getR28_other() != null) {
								R28cell3.setCellValue(record.getR28_other().doubleValue());
								R28cell3.setCellStyle(numberStyle);
							} else {
								R28cell3.setCellValue("");
								R28cell3.setCellStyle(textStyle);
							}
// R29 Col B
							row = sheet.getRow(28);
							Cell R29cell1 = row.createCell(1);
							if (record.getR29_import() != null) {
								R29cell1.setCellValue(record.getR29_import().doubleValue());
								R29cell1.setCellStyle(numberStyle);
							} else {
								R29cell1.setCellValue("");
								R29cell1.setCellStyle(textStyle);
							}
// R29 Col C
							Cell R29cell2 = row.createCell(2);
							if (record.getR29_investment() != null) {
								R29cell2.setCellValue(record.getR29_investment().doubleValue());
								R29cell2.setCellStyle(numberStyle);
							} else {
								R29cell2.setCellValue("");
								R29cell2.setCellStyle(textStyle);
							}
// R29 Col D
							Cell R29cell3 = row.createCell(3);
							if (record.getR29_other() != null) {
								R29cell3.setCellValue(record.getR29_other().doubleValue());
								R29cell3.setCellStyle(numberStyle);
							} else {
								R29cell3.setCellValue("");
								R29cell3.setCellStyle(textStyle);
							}

// R30 Col B
							row = sheet.getRow(29);
							Cell R30cell1 = row.createCell(1);
							if (record.getR30_import() != null) {
								R30cell1.setCellValue(record.getR30_import().doubleValue());
								R30cell1.setCellStyle(numberStyle);
							} else {
								R30cell1.setCellValue("");
								R30cell1.setCellStyle(textStyle);
							}
// R30 Col C
							Cell R30cell2 = row.createCell(2);
							if (record.getR30_investment() != null) {
								R30cell2.setCellValue(record.getR30_investment().doubleValue());
								R30cell2.setCellStyle(numberStyle);
							} else {
								R30cell2.setCellValue("");
								R30cell2.setCellStyle(textStyle);
							}
// R30 Col D
							Cell R30cell3 = row.createCell(3);
							if (record.getR30_other() != null) {
								R30cell3.setCellValue(record.getR30_other().doubleValue());
								R30cell3.setCellStyle(numberStyle);
							} else {
								R30cell3.setCellValue("");
								R30cell3.setCellStyle(textStyle);
							}
// R31 Col B
							row = sheet.getRow(30);
							Cell R31cell1 = row.createCell(1);
							if (record.getR31_import() != null) {
								R31cell1.setCellValue(record.getR31_import().doubleValue());
								R31cell1.setCellStyle(numberStyle);
							} else {
								R31cell1.setCellValue("");
								R31cell1.setCellStyle(textStyle);
							}
// R31 Col C
							Cell R31cell2 = row.createCell(2);
							if (record.getR31_investment() != null) {
								R31cell2.setCellValue(record.getR31_investment().doubleValue());
								R31cell2.setCellStyle(numberStyle);
							} else {
								R31cell2.setCellValue("");
								R31cell2.setCellStyle(textStyle);
							}
// R31 Col D
							Cell R31cell3 = row.createCell(3);
							if (record.getR31_other() != null) {
								R31cell3.setCellValue(record.getR31_other().doubleValue());
								R31cell3.setCellStyle(numberStyle);
							} else {
								R31cell3.setCellValue("");
								R31cell3.setCellStyle(textStyle);
							}
// R32 Col B
							row = sheet.getRow(31);
							Cell R32cell1 = row.createCell(1);
							if (record.getR32_import() != null) {
								R32cell1.setCellValue(record.getR32_import().doubleValue());
								R32cell1.setCellStyle(numberStyle);
							} else {
								R32cell1.setCellValue("");
								R32cell1.setCellStyle(textStyle);
							}
// R32 Col C
							Cell R32cell2 = row.createCell(2);
							if (record.getR32_investment() != null) {
								R32cell2.setCellValue(record.getR32_investment().doubleValue());
								R32cell2.setCellStyle(numberStyle);
							} else {
								R32cell2.setCellValue("");
								R32cell2.setCellStyle(textStyle);
							}
// R32 Col D
							Cell R32cell3 = row.createCell(3);
							if (record.getR32_other() != null) {
								R32cell3.setCellValue(record.getR32_other().doubleValue());
								R32cell3.setCellStyle(numberStyle);
							} else {
								R32cell3.setCellValue("");
								R32cell3.setCellStyle(textStyle);
							}
// R33 Col B
							row = sheet.getRow(32);
							Cell R33cell1 = row.createCell(1);
							if (record.getR33_import() != null) {
								R33cell1.setCellValue(record.getR33_import().doubleValue());
								R33cell1.setCellStyle(numberStyle);
							} else {
								R33cell1.setCellValue("");
								R33cell1.setCellStyle(textStyle);
							}
// R33 Col C
							Cell R33cell2 = row.createCell(2);
							if (record.getR33_investment() != null) {
								R33cell2.setCellValue(record.getR33_investment().doubleValue());
								R33cell2.setCellStyle(numberStyle);
							} else {
								R33cell2.setCellValue("");
								R33cell2.setCellStyle(textStyle);
							}
// R33 Col D
							Cell R33cell3 = row.createCell(3);
							if (record.getR33_other() != null) {
								R33cell3.setCellValue(record.getR33_other().doubleValue());
								R33cell3.setCellStyle(numberStyle);
							} else {
								R33cell3.setCellValue("");
								R33cell3.setCellStyle(textStyle);
							}

//Entity 3

							row = sheet.getRow(27);
							Cell R28cell1e3 = row.createCell(8);
							if (record.getR28_residents() != null) {
								R28cell1e3.setCellValue(record.getR28_residents().doubleValue());
								R28cell1e3.setCellStyle(numberStyle);
							} else {
								R28cell1e3.setCellValue("");
								R28cell1e3.setCellStyle(textStyle);
							}
// R28 Col C
							Cell R28cell2e3 = row.createCell(9);
							if (record.getR28_non_residents() != null) {
								R28cell2e3.setCellValue(record.getR28_non_residents().doubleValue());
								R28cell2e3.setCellStyle(numberStyle);
							} else {
								R28cell2e3.setCellValue("");
								R28cell2e3.setCellStyle(textStyle);
							}
// R29 Col B
							row = sheet.getRow(28);
							Cell R29cell1e3 = row.createCell(8);
							if (record.getR29_residents() != null) {
								R29cell1e3.setCellValue(record.getR29_residents().doubleValue());
								R29cell1e3.setCellStyle(numberStyle);
							} else {
								R29cell1e3.setCellValue("");
								R29cell1e3.setCellStyle(textStyle);
							}
// R29 Col C
							Cell R29cell2e3 = row.createCell(9);
							if (record.getR29_non_residents() != null) {
								R29cell2e3.setCellValue(record.getR29_non_residents().doubleValue());
								R29cell2e3.setCellStyle(numberStyle);
							} else {
								R29cell2e3.setCellValue("");
								R29cell2e3.setCellStyle(textStyle);
							}
// R30 Col B
							row = sheet.getRow(29);
							Cell R30cell1e3 = row.createCell(8);
							if (record.getR30_residents() != null) {
								R30cell1e3.setCellValue(record.getR30_residents().doubleValue());
								R30cell1e3.setCellStyle(numberStyle);
							} else {
								R30cell1e3.setCellValue("");
								R30cell1e3.setCellStyle(textStyle);
							}
// R30 Col C
							Cell R30cell2e3 = row.createCell(9);
							if (record.getR30_non_residents() != null) {
								R30cell2e3.setCellValue(record.getR30_non_residents().doubleValue());
								R30cell2e3.setCellStyle(numberStyle);
							} else {
								R30cell2e3.setCellValue("");
								R30cell2e3.setCellStyle(textStyle);
							}
// R31 Col B
							row = sheet.getRow(30);
							Cell R31cell1e3 = row.createCell(8);
							if (record.getR31_residents() != null) {
								R31cell1e3.setCellValue(record.getR31_residents().doubleValue());
								R31cell1e3.setCellStyle(numberStyle);
							} else {
								R31cell1e3.setCellValue("");
								R31cell1e3.setCellStyle(textStyle);
							}
// R31 Col C
							Cell R31cell2e3 = row.createCell(9);
							if (record.getR31_non_residents() != null) {
								R31cell2e3.setCellValue(record.getR31_non_residents().doubleValue());
								R31cell2e3.setCellStyle(numberStyle);
							} else {
								R31cell2e3.setCellValue("");
								R31cell2e3.setCellStyle(textStyle);
							}

// R32 Col B
							row = sheet.getRow(31);
							Cell R32cell1e3 = row.createCell(8);
							if (record.getR32_residents() != null) {
								R32cell1e3.setCellValue(record.getR32_residents().doubleValue());
								R32cell1e3.setCellStyle(numberStyle);
							} else {
								R32cell1e3.setCellValue("");
								R32cell1e3.setCellStyle(textStyle);
							}
// R32 Col C
							Cell R32cell2e3 = row.createCell(9);
							if (record.getR32_non_residents() != null) {
								R32cell2e3.setCellValue(record.getR32_non_residents().doubleValue());
								R32cell2e3.setCellStyle(numberStyle);
							} else {
								R32cell2e3.setCellValue("");
								R32cell2e3.setCellStyle(textStyle);
							}
// R33 Col B
							row = sheet.getRow(32);
							Cell R33cell1e3 = row.createCell(8);
							if (record.getR33_residents() != null) {
								R33cell1e3.setCellValue(record.getR33_residents().doubleValue());
								R33cell1e3.setCellStyle(numberStyle);
							} else {
								R33cell1e3.setCellValue("");
								R33cell1e3.setCellStyle(textStyle);
							}
// R33 Col C
							Cell R33cell2e3 = row.createCell(9);
							if (record.getR33_non_residents() != null) {
								R33cell2e3.setCellValue(record.getR33_non_residents().doubleValue());
								R33cell2e3.setCellStyle(numberStyle);
							} else {
								R33cell2e3.setCellValue("");
								R33cell2e3.setCellStyle(textStyle);
							}

						}
						workbook.setForceFormulaRecalculation(true);
					} else {

					}

					// Write the final workbook content to the in-memory stream.
					workbook.write(out);

					logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());
					ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder
							.getRequestAttributes();
					if (attrs != null) {
						HttpServletRequest request = attrs.getRequest();
						String userid = (String) request.getSession().getAttribute("USERID");
						auditService.createBusinessAudit(userid, "DOWNLOAD", "M_DEP3 SUMMARY", null,
								"M_DEP3_SUMMARYTABLE");
					}
					return out.toByteArray();
				}
			}
		}
	}

	// Normal Email Excel
	// ------------------------------
	// GENERATE EMAIL EXCEL REPORT
	// ------------------------------
	public byte[] BRRS_M_DEP3EmailExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Email Excel generation process in memory.");

		if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {
			try {
				// Redirecting to Archival
				return BRRS_M_DEP3EmailArchivalExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
//		} else if ("RESUB".equalsIgnoreCase(type) && version != null) {
//			logger.info("Service: Generating RESUB report for version {}", version);
//
//			try {
//				// ✅ Redirecting to Resub Excel
//				return BRRS_M_DEP3ResubEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
//						version);
//
//			} catch (ParseException e) {
//				logger.error("Invalid report date format: {}", fromdate, e);
//				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
//			}
		} else {

			List<M_DEP3_Summary_Entity> dataList = jdbcTemplate.query(
					"SELECT * FROM BRRS_M_DEP3_SUMMARYTABLE WHERE REPORT_DATE = ?",
					new Object[] { dateformat.parse(todate) }, new M_DEP3_Summary_EntityRowMapper());

			if (dataList.isEmpty()) {
				logger.warn("Service: No data found for BRRS_M_DEP3 report. Returning empty result.");
				return new byte[0];
			}

			String templateDir = env.getProperty("output.exportpathtemp");
			String templateFileName = filename;
			System.out.println(filename);
			Path templatePath = Paths.get(templateDir, templateFileName);
			System.out.println(templatePath);

			logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

			if (!Files.exists(templatePath)) {
				// This specific exception will be caught by the controller.
				throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
			}
			if (!Files.isReadable(templatePath)) {
				// A specific exception for permission errors.
				throw new SecurityException("Template file exists but is not readable (check permissions): "
						+ templatePath.toAbsolutePath());
			}

			// This try-with-resources block is perfect. It guarantees all resources are
			// closed automatically.
			try (InputStream templateInputStream = Files.newInputStream(templatePath);
					Workbook workbook = WorkbookFactory.create(templateInputStream);
					ByteArrayOutputStream out = new ByteArrayOutputStream()) {

				Sheet sheet = workbook.getSheetAt(0);

				// --- Style Definitions ---
				CreationHelper createHelper = workbook.getCreationHelper();

				CellStyle dateStyle = workbook.createCellStyle();
				dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
				dateStyle.setBorderBottom(BorderStyle.THIN);
				dateStyle.setBorderTop(BorderStyle.THIN);
				dateStyle.setBorderLeft(BorderStyle.THIN);
				dateStyle.setBorderRight(BorderStyle.THIN);

				CellStyle textStyle = workbook.createCellStyle();
				textStyle.setBorderBottom(BorderStyle.THIN);
				textStyle.setBorderTop(BorderStyle.THIN);
				textStyle.setBorderLeft(BorderStyle.THIN);
				textStyle.setBorderRight(BorderStyle.THIN);

				// Create the font
				Font font = workbook.createFont();
				font.setFontHeightInPoints((short) 8); // size 8
				font.setFontName("Arial");

				CellStyle numberStyle = workbook.createCellStyle();
				// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
				numberStyle.setBorderBottom(BorderStyle.THIN);
				numberStyle.setBorderTop(BorderStyle.THIN);
				numberStyle.setBorderLeft(BorderStyle.THIN);
				numberStyle.setBorderRight(BorderStyle.THIN);
				numberStyle.setFont(font);
				// Exchange rates (Buy / Mid / Sell) are shown to 4 decimals
				CellStyle rateStyle = workbook.createCellStyle();
				rateStyle.cloneStyleFrom(numberStyle);
				rateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("0.0000"));
				// --- End of Style Definitions ---

				int startRow = 6;

				if (!dataList.isEmpty()) {
					for (int i = 0; i < dataList.size(); i++) {
						M_DEP3_Summary_Entity record = dataList.get(i);
						System.out.println("rownumber=" + startRow + i);
						Row row = sheet.getRow(startRow + i);
						if (row == null) {
							row = sheet.createRow(startRow + i);
						}
//EMAIL
						Cell R12Cell = row.createCell(2);

						if (record.getReportDate() != null) {

							R12Cell.setCellValue(record.getReportDate());

							R12Cell.setCellStyle(dateStyle);

						} else {

							R12Cell.setCellValue("");

							R12Cell.setCellStyle(textStyle);
						}
						row = sheet.getRow(10);
						// R11 Col B

						Cell R11cell1 = row.createCell(1);
						if (record.getR11_ex_rate_buy() != null) {
							R11cell1.setCellValue(record.getR11_ex_rate_buy().doubleValue());
							R11cell1.setCellStyle(rateStyle);
						} else {
							R11cell1.setCellValue("");
							R11cell1.setCellStyle(textStyle);
						}

// R11 Col C
						Cell R11cell2 = row.createCell(2);
						if (record.getR11_ex_rate_mid() != null) {
							R11cell2.setCellValue(record.getR11_ex_rate_mid().doubleValue());
							R11cell2.setCellStyle(rateStyle);
						} else {
							R11cell2.setCellValue("");
							R11cell2.setCellStyle(textStyle);
						}

// R11 Col D
						Cell R11cell3 = row.createCell(3);
						if (record.getR11_ex_rate_sell() != null) {
							R11cell3.setCellValue(record.getR11_ex_rate_sell().doubleValue());
							R11cell3.setCellStyle(rateStyle);
						} else {
							R11cell3.setCellValue("");
							R11cell3.setCellStyle(textStyle);
						}

// R11 Col E
						Cell R11cell4 = row.createCell(4);
						if (record.getR11_current() != null) {
							R11cell4.setCellValue(record.getR11_current().doubleValue());
							R11cell4.setCellStyle(numberStyle);
						} else {
							R11cell4.setCellValue("");
							R11cell1.setCellStyle(textStyle);
						}

// R11 Col F
						Cell R11cell5 = row.createCell(5);
						if (record.getR11_call() != null) {
							R11cell5.setCellValue(record.getR11_call().doubleValue());
							R11cell5.setCellStyle(numberStyle);
						} else {
							R11cell5.setCellValue("");
							R11cell5.setCellStyle(textStyle);
						}

// R11 Col G
						Cell R11cell6 = row.createCell(6);
						if (record.getR11_savings() != null) {
							R11cell6.setCellValue(record.getR11_savings().doubleValue());
							R11cell6.setCellStyle(numberStyle);
						} else {
							R11cell6.setCellValue("");
							R11cell6.setCellStyle(textStyle);

						}

// R11 Col H
						Cell R11cell7 = row.createCell(7);
						if (record.getR11_notice_0to31() != null) {
							R11cell7.setCellValue(record.getR11_notice_0to31().doubleValue());
							R11cell7.setCellStyle(numberStyle);
						} else {
							R11cell7.setCellValue("");
							R11cell7.setCellStyle(textStyle);

						}

// R11 Col I
						Cell R11cell8 = row.createCell(8);
						if (record.getR11_notice_32to88() != null) {
							R11cell8.setCellValue(record.getR11_notice_32to88().doubleValue());
							R11cell8.setCellStyle(numberStyle);
						} else {
							R11cell8.setCellValue("");
							R11cell8.setCellStyle(textStyle);
						}

// R11 Col J
						Cell R11cell9 = row.createCell(9);
						if (record.getR11_fix_depo_91_day_depo() != null) {
							R11cell9.setCellValue(record.getR11_fix_depo_91_day_depo().doubleValue());
							R11cell9.setCellStyle(numberStyle);
						} else {
							R11cell9.setCellValue("");
							R11cell9.setCellStyle(textStyle);
						}

// R11 Col K
						Cell R11cell10 = row.createCell(10);
						if (record.getR11_fix_depo_1to2() != null) {
							R11cell10.setCellValue(record.getR11_fix_depo_1to2().doubleValue());
							R11cell10.setCellStyle(numberStyle);
						} else {
							R11cell10.setCellValue("");
							R11cell10.setCellStyle(textStyle);
						}

// R11 Col L
						Cell R11cell11 = row.createCell(11);
						if (record.getR11_fix_depo_4to6() != null) {
							R11cell11.setCellValue(record.getR11_fix_depo_4to6().doubleValue());
							R11cell11.setCellStyle(numberStyle);
						} else {
							R11cell11.setCellValue("");
							R11cell11.setCellStyle(textStyle);
						}

// R11 Col M
						Cell R11cell12 = row.createCell(12);
						if (record.getR11_fix_depo_7to12() != null) {
							R11cell12.setCellValue(record.getR11_fix_depo_7to12().doubleValue());
							R11cell12.setCellStyle(numberStyle);
						} else {
							R11cell12.setCellValue("");
							R11cell12.setCellStyle(textStyle);
						}

// R11 Col N
						Cell R11cell13 = row.createCell(13);
						if (record.getR11_fix_depo_13to18() != null) {
							R11cell13.setCellValue(record.getR11_fix_depo_13to18().doubleValue());
							R11cell13.setCellStyle(numberStyle);
						} else {
							R11cell13.setCellValue("");
							R11cell13.setCellStyle(textStyle);
						}

// R11 Col O
						Cell R11cell14 = row.createCell(14);
						if (record.getR11_fix_depo_19to24() != null) {
							R11cell14.setCellValue(record.getR11_fix_depo_19to24().doubleValue());
							R11cell14.setCellStyle(numberStyle);
						} else {
							R11cell14.setCellValue("");
							R11cell14.setCellStyle(textStyle);
						}

// R11 Col P
						Cell R11cell15 = row.createCell(15);
						if (record.getR11_fix_depo_over24() != null) {
							R11cell15.setCellValue(record.getR11_fix_depo_over24().doubleValue());
							R11cell15.setCellStyle(numberStyle);
						} else {
							R11cell15.setCellValue("");
							R11cell15.setCellStyle(textStyle);
						}

// R11 Col Q
						Cell R11cell16 = row.createCell(16);
						if (record.getR11_cer_of_depo() != null) {
							R11cell16.setCellValue(record.getR11_cer_of_depo().doubleValue());
							R11cell16.setCellStyle(numberStyle);
						} else {
							R11cell16.setCellValue("");
							R11cell16.setCellStyle(textStyle);

						}

// R11 Col S
						Cell R11cell18 = row.createCell(18);
						if (record.getR11_pula_equivalent() != null) {
							R11cell18.setCellValue(record.getR11_pula_equivalent().doubleValue());
							R11cell18.setCellStyle(numberStyle);
						} else {
							R11cell18.setCellValue("");
							R11cell18.setCellStyle(textStyle);
						}

// R11 Col T
						Cell R11cell19 = row.createCell(19);
						if (record.getR11_avg_pula_equivalent() != null) {
							R11cell19.setCellValue(record.getR11_avg_pula_equivalent().doubleValue());
							R11cell19.setCellStyle(numberStyle);
						} else {
							R11cell19.setCellValue("");
							R11cell19.setCellStyle(textStyle);
						}
						row = sheet.getRow(11);
// R12 Col B
						Cell R12cell1 = row.createCell(1);
						if (record.getR12_ex_rate_buy() != null) {
							R12cell1.setCellValue(record.getR12_ex_rate_buy().doubleValue());
							R12cell1.setCellStyle(rateStyle);
						} else {
							R12cell1.setCellValue("");
							R12cell1.setCellStyle(textStyle);
						}

// R12 Col C
						Cell R12cell2 = row.createCell(2);
						if (record.getR12_ex_rate_mid() != null) {
							R12cell2.setCellValue(record.getR12_ex_rate_mid().doubleValue());
							R12cell2.setCellStyle(rateStyle);
						} else {
							R12cell2.setCellValue("");
							R12cell2.setCellStyle(textStyle);
						}

// R12 Col D
						Cell R12cell3 = row.createCell(3);
						if (record.getR12_ex_rate_sell() != null) {
							R12cell3.setCellValue(record.getR12_ex_rate_sell().doubleValue());
							R12cell3.setCellStyle(rateStyle);
						} else {
							R12cell3.setCellValue("");
							R12cell3.setCellStyle(textStyle);
						}

// R12 Col E
						Cell R12cell4 = row.createCell(4);
						if (record.getR12_current() != null) {
							R12cell4.setCellValue(record.getR12_current().doubleValue());
							R12cell4.setCellStyle(numberStyle);
						} else {
							R12cell4.setCellValue("");
							R12cell1.setCellStyle(textStyle);
						}

// R12 Col F
						Cell R12cell5 = row.createCell(5);
						if (record.getR12_call() != null) {
							R12cell5.setCellValue(record.getR12_call().doubleValue());
							R12cell5.setCellStyle(numberStyle);
						} else {
							R12cell5.setCellValue("");
							R12cell5.setCellStyle(textStyle);
						}

// R12 Col G
						Cell R12cell6 = row.createCell(6);
						if (record.getR12_savings() != null) {
							R12cell6.setCellValue(record.getR12_savings().doubleValue());
							R12cell6.setCellStyle(numberStyle);
						} else {
							R12cell6.setCellValue("");
							R12cell6.setCellStyle(textStyle);

						}

// R12 Col H
						Cell R12cell7 = row.createCell(7);
						if (record.getR12_notice_0to31() != null) {
							R12cell7.setCellValue(record.getR12_notice_0to31().doubleValue());
							R12cell7.setCellStyle(numberStyle);
						} else {
							R12cell7.setCellValue("");
							R12cell7.setCellStyle(textStyle);

						}

// R12 Col I
						Cell R12cell8 = row.createCell(8);
						if (record.getR12_notice_32to88() != null) {
							R12cell8.setCellValue(record.getR12_notice_32to88().doubleValue());
							R12cell8.setCellStyle(numberStyle);
						} else {
							R12cell8.setCellValue("");
							R12cell8.setCellStyle(textStyle);
						}

// R12 Col J
						Cell R12cell9 = row.createCell(9);
						if (record.getR12_fix_depo_91_day_depo() != null) {
							R12cell9.setCellValue(record.getR12_fix_depo_91_day_depo().doubleValue());
							R12cell9.setCellStyle(numberStyle);
						} else {
							R12cell9.setCellValue("");
							R12cell9.setCellStyle(textStyle);
						}

// R12 Col K
						Cell R12cell10 = row.createCell(10);
						if (record.getR12_fix_depo_1to2() != null) {
							R12cell10.setCellValue(record.getR12_fix_depo_1to2().doubleValue());
							R12cell10.setCellStyle(numberStyle);
						} else {
							R12cell10.setCellValue("");
							R12cell10.setCellStyle(textStyle);
						}

// R12 Col L
						Cell R12cell11 = row.createCell(11);
						if (record.getR12_fix_depo_4to6() != null) {
							R12cell11.setCellValue(record.getR12_fix_depo_4to6().doubleValue());
							R12cell11.setCellStyle(numberStyle);
						} else {
							R12cell11.setCellValue("");
							R12cell11.setCellStyle(textStyle);
						}

// R12 Col M
						Cell R12cell12 = row.createCell(12);
						if (record.getR12_fix_depo_7to12() != null) {
							R12cell12.setCellValue(record.getR12_fix_depo_7to12().doubleValue());
							R12cell12.setCellStyle(numberStyle);
						} else {
							R12cell12.setCellValue("");
							R12cell12.setCellStyle(textStyle);
						}

// R12 Col N
						Cell R12cell13 = row.createCell(13);
						if (record.getR12_fix_depo_13to18() != null) {
							R12cell13.setCellValue(record.getR12_fix_depo_13to18().doubleValue());
							R12cell13.setCellStyle(numberStyle);
						} else {
							R12cell13.setCellValue("");
							R12cell13.setCellStyle(textStyle);
						}

// R12 Col O
						Cell R12cell14 = row.createCell(14);
						if (record.getR12_fix_depo_19to24() != null) {
							R12cell14.setCellValue(record.getR12_fix_depo_19to24().doubleValue());
							R12cell14.setCellStyle(numberStyle);
						} else {
							R12cell14.setCellValue("");
							R12cell14.setCellStyle(textStyle);
						}

// R12 Col P
						Cell R12cell15 = row.createCell(15);
						if (record.getR12_fix_depo_over24() != null) {
							R12cell15.setCellValue(record.getR12_fix_depo_over24().doubleValue());
							R12cell15.setCellStyle(numberStyle);
						} else {
							R12cell15.setCellValue("");
							R12cell15.setCellStyle(textStyle);
						}

// R12 Col Q
						Cell R12cell16 = row.createCell(16);
						if (record.getR12_cer_of_depo() != null) {
							R12cell16.setCellValue(record.getR12_cer_of_depo().doubleValue());
							R12cell16.setCellStyle(numberStyle);
						} else {
							R12cell16.setCellValue("");
							R12cell16.setCellStyle(textStyle);
						}

// R12 Col S
						Cell R12cell18 = row.createCell(18);
						if (record.getR12_pula_equivalent() != null) {
							R12cell18.setCellValue(record.getR12_pula_equivalent().doubleValue());
							R12cell18.setCellStyle(numberStyle);
						} else {
							R12cell18.setCellValue("");
							R12cell18.setCellStyle(textStyle);
						}

// R12 Col T
						Cell R12cell19 = row.createCell(19);
						if (record.getR12_avg_pula_equivalent() != null) {
							R12cell19.setCellValue(record.getR12_avg_pula_equivalent().doubleValue());
							R12cell19.setCellStyle(numberStyle);
						} else {
							R12cell19.setCellValue("");
							R12cell19.setCellStyle(textStyle);
						}

// R13 Col B
						row = sheet.getRow(12);
						Cell R13cell1 = row.createCell(1);
						if (record.getR13_ex_rate_buy() != null) {
							R13cell1.setCellValue(record.getR13_ex_rate_buy().doubleValue());
							R13cell1.setCellStyle(rateStyle);
						} else {
							R13cell1.setCellValue("");
							R13cell1.setCellStyle(textStyle);
						}

// R13 Col C
						Cell R13cell2 = row.createCell(2);
						if (record.getR13_ex_rate_mid() != null) {
							R13cell2.setCellValue(record.getR13_ex_rate_mid().doubleValue());
							R13cell2.setCellStyle(rateStyle);
						} else {
							R13cell2.setCellValue("");
							R13cell2.setCellStyle(textStyle);
						}

// R13 Col D
						Cell R13cell3 = row.createCell(3);
						if (record.getR13_ex_rate_sell() != null) {
							R13cell3.setCellValue(record.getR13_ex_rate_sell().doubleValue());
							R13cell3.setCellStyle(rateStyle);
						} else {
							R13cell3.setCellValue("");
							R13cell3.setCellStyle(textStyle);
						}

// R13 Col E
						Cell R13cell4 = row.createCell(4);
						if (record.getR13_current() != null) {
							R13cell4.setCellValue(record.getR13_current().doubleValue());
							R13cell4.setCellStyle(numberStyle);
						} else {
							R13cell4.setCellValue("");
							R13cell1.setCellStyle(textStyle);
						}

// R13 Col F
						Cell R13cell5 = row.createCell(5);
						if (record.getR13_call() != null) {
							R13cell5.setCellValue(record.getR13_call().doubleValue());
							R13cell5.setCellStyle(numberStyle);
						} else {
							R13cell5.setCellValue("");
							R13cell5.setCellStyle(textStyle);
						}

// R13 Col G
						Cell R13cell6 = row.createCell(6);
						if (record.getR13_savings() != null) {
							R13cell6.setCellValue(record.getR13_savings().doubleValue());
							R13cell6.setCellStyle(numberStyle);
						} else {
							R13cell6.setCellValue("");
							R13cell6.setCellStyle(textStyle);

						}

// R13 Col H
						Cell R13cell7 = row.createCell(7);
						if (record.getR13_notice_0to31() != null) {
							R13cell7.setCellValue(record.getR13_notice_0to31().doubleValue());
							R13cell7.setCellStyle(numberStyle);
						} else {
							R13cell7.setCellValue("");
							R13cell7.setCellStyle(textStyle);

						}

// R13 Col I
						Cell R13cell8 = row.createCell(8);
						if (record.getR13_notice_32to88() != null) {
							R13cell8.setCellValue(record.getR13_notice_32to88().doubleValue());
							R13cell8.setCellStyle(numberStyle);
						} else {
							R13cell8.setCellValue("");
							R13cell8.setCellStyle(textStyle);
						}

// R13 Col J
						Cell R13cell9 = row.createCell(9);
						if (record.getR13_fix_depo_91_day_depo() != null) {
							R13cell9.setCellValue(record.getR13_fix_depo_91_day_depo().doubleValue());
							R13cell9.setCellStyle(numberStyle);
						} else {
							R13cell9.setCellValue("");
							R13cell9.setCellStyle(textStyle);
						}

// R13 Col K
						Cell R13cell10 = row.createCell(10);
						if (record.getR13_fix_depo_1to2() != null) {
							R13cell10.setCellValue(record.getR13_fix_depo_1to2().doubleValue());
							R13cell10.setCellStyle(numberStyle);
						} else {
							R13cell10.setCellValue("");
							R13cell10.setCellStyle(textStyle);
						}

// R13 Col L
						Cell R13cell11 = row.createCell(11);
						if (record.getR13_fix_depo_4to6() != null) {
							R13cell11.setCellValue(record.getR13_fix_depo_4to6().doubleValue());
							R13cell11.setCellStyle(numberStyle);
						} else {
							R13cell11.setCellValue("");
							R13cell11.setCellStyle(textStyle);
						}

// R13 Col M
						Cell R13cell12 = row.createCell(12);
						if (record.getR13_fix_depo_7to12() != null) {
							R13cell12.setCellValue(record.getR13_fix_depo_7to12().doubleValue());
							R13cell12.setCellStyle(numberStyle);
						} else {
							R13cell12.setCellValue("");
							R13cell12.setCellStyle(textStyle);
						}

// R13 Col N
						Cell R13cell13 = row.createCell(13);
						if (record.getR13_fix_depo_13to18() != null) {
							R13cell13.setCellValue(record.getR13_fix_depo_13to18().doubleValue());
							R13cell13.setCellStyle(numberStyle);
						} else {
							R13cell13.setCellValue("");
							R13cell13.setCellStyle(textStyle);
						}

// R13 Col O
						Cell R13cell14 = row.createCell(14);
						if (record.getR13_fix_depo_19to24() != null) {
							R13cell14.setCellValue(record.getR13_fix_depo_19to24().doubleValue());
							R13cell14.setCellStyle(numberStyle);
						} else {
							R13cell14.setCellValue("");
							R13cell14.setCellStyle(textStyle);
						}

// R13 Col P
						Cell R13cell15 = row.createCell(15);
						if (record.getR13_fix_depo_over24() != null) {
							R13cell15.setCellValue(record.getR13_fix_depo_over24().doubleValue());
							R13cell15.setCellStyle(numberStyle);
						} else {
							R13cell15.setCellValue("");
							R13cell15.setCellStyle(textStyle);
						}

// R13 Col Q
						Cell R13cell16 = row.createCell(16);
						if (record.getR13_cer_of_depo() != null) {
							R13cell16.setCellValue(record.getR13_cer_of_depo().doubleValue());
							R13cell16.setCellStyle(numberStyle);
						} else {
							R13cell16.setCellValue("");
							R13cell16.setCellStyle(textStyle);
						}

// R13 Col S
						Cell R13cell18 = row.createCell(18);
						if (record.getR13_pula_equivalent() != null) {
							R13cell18.setCellValue(record.getR13_pula_equivalent().doubleValue());
							R13cell18.setCellStyle(numberStyle);
						} else {
							R13cell18.setCellValue("");
							R13cell18.setCellStyle(textStyle);
						}

// R13 Col T
						Cell R13cell19 = row.createCell(19);
						if (record.getR13_avg_pula_equivalent() != null) {
							R13cell19.setCellValue(record.getR13_avg_pula_equivalent().doubleValue());
							R13cell19.setCellStyle(numberStyle);
						} else {
							R13cell19.setCellValue("");
							R13cell19.setCellStyle(textStyle);
						}

// R14 Col B
						row = sheet.getRow(13);
						Cell R14cell1 = row.createCell(1);
						if (record.getR14_ex_rate_buy() != null) {
							R14cell1.setCellValue(record.getR14_ex_rate_buy().doubleValue());
							R14cell1.setCellStyle(rateStyle);
						} else {
							R14cell1.setCellValue("");
							R14cell1.setCellStyle(textStyle);
						}

// R14 Col C
						Cell R14cell2 = row.createCell(2);
						if (record.getR14_ex_rate_mid() != null) {
							R14cell2.setCellValue(record.getR14_ex_rate_mid().doubleValue());
							R14cell2.setCellStyle(rateStyle);
						} else {
							R14cell2.setCellValue("");
							R14cell2.setCellStyle(textStyle);
						}

// R14 Col D
						Cell R14cell3 = row.createCell(3);
						if (record.getR14_ex_rate_sell() != null) {
							R14cell3.setCellValue(record.getR14_ex_rate_sell().doubleValue());
							R14cell3.setCellStyle(rateStyle);
						} else {
							R14cell3.setCellValue("");
							R14cell3.setCellStyle(textStyle);
						}

// R14 Col E
						Cell R14cell4 = row.createCell(4);
						if (record.getR14_current() != null) {
							R14cell4.setCellValue(record.getR14_current().doubleValue());
							R14cell4.setCellStyle(numberStyle);
						} else {
							R14cell4.setCellValue("");
							R14cell1.setCellStyle(textStyle);
						}

// R14 Col F
						Cell R14cell5 = row.createCell(5);
						if (record.getR14_call() != null) {
							R14cell5.setCellValue(record.getR14_call().doubleValue());
							R14cell5.setCellStyle(numberStyle);
						} else {
							R14cell5.setCellValue("");
							R14cell5.setCellStyle(textStyle);
						}

// R14 Col G
						Cell R14cell6 = row.createCell(6);
						if (record.getR14_savings() != null) {
							R14cell6.setCellValue(record.getR14_savings().doubleValue());
							R14cell6.setCellStyle(numberStyle);
						} else {
							R14cell6.setCellValue("");
							R14cell6.setCellStyle(textStyle);

						}

// R14 Col H
						Cell R14cell7 = row.createCell(7);
						if (record.getR14_notice_0to31() != null) {
							R14cell7.setCellValue(record.getR14_notice_0to31().doubleValue());
							R14cell7.setCellStyle(numberStyle);
						} else {
							R14cell7.setCellValue("");
							R14cell7.setCellStyle(textStyle);

						}

// R14 Col I
						Cell R14cell8 = row.createCell(8);
						if (record.getR14_notice_32to88() != null) {
							R14cell8.setCellValue(record.getR14_notice_32to88().doubleValue());
							R14cell8.setCellStyle(numberStyle);
						} else {
							R14cell8.setCellValue("");
							R14cell8.setCellStyle(textStyle);
						}

// R14 Col J
						Cell R14cell9 = row.createCell(9);
						if (record.getR14_fix_depo_91_day_depo() != null) {
							R14cell9.setCellValue(record.getR14_fix_depo_91_day_depo().doubleValue());
							R14cell9.setCellStyle(numberStyle);
						} else {
							R14cell9.setCellValue("");
							R14cell9.setCellStyle(textStyle);
						}

// R14 Col K
						Cell R14cell10 = row.createCell(10);
						if (record.getR14_fix_depo_1to2() != null) {
							R14cell10.setCellValue(record.getR14_fix_depo_1to2().doubleValue());
							R14cell10.setCellStyle(numberStyle);
						} else {
							R14cell10.setCellValue("");
							R14cell10.setCellStyle(textStyle);
						}

// R14 Col L
						Cell R14cell11 = row.createCell(11);
						if (record.getR14_fix_depo_4to6() != null) {
							R14cell11.setCellValue(record.getR14_fix_depo_4to6().doubleValue());
							R14cell11.setCellStyle(numberStyle);
						} else {
							R14cell11.setCellValue("");
							R14cell11.setCellStyle(textStyle);
						}

// R14 Col M
						Cell R14cell12 = row.createCell(12);
						if (record.getR14_fix_depo_7to12() != null) {
							R14cell12.setCellValue(record.getR14_fix_depo_7to12().doubleValue());
							R14cell12.setCellStyle(numberStyle);
						} else {
							R14cell12.setCellValue("");
							R14cell12.setCellStyle(textStyle);
						}

// R14 Col N
						Cell R14cell13 = row.createCell(13);
						if (record.getR14_fix_depo_13to18() != null) {
							R14cell13.setCellValue(record.getR14_fix_depo_13to18().doubleValue());
							R14cell13.setCellStyle(numberStyle);
						} else {
							R14cell13.setCellValue("");
							R14cell13.setCellStyle(textStyle);
						}

// R14 Col O
						Cell R14cell14 = row.createCell(14);
						if (record.getR14_fix_depo_19to24() != null) {
							R14cell14.setCellValue(record.getR14_fix_depo_19to24().doubleValue());
							R14cell14.setCellStyle(numberStyle);
						} else {
							R14cell14.setCellValue("");
							R14cell14.setCellStyle(textStyle);
						}

// R14 Col P
						Cell R14cell15 = row.createCell(15);
						if (record.getR14_fix_depo_over24() != null) {
							R14cell15.setCellValue(record.getR14_fix_depo_over24().doubleValue());
							R14cell15.setCellStyle(numberStyle);
						} else {
							R14cell15.setCellValue("");
							R14cell15.setCellStyle(textStyle);
						}

// R14 Col Q
						Cell R14cell16 = row.createCell(16);
						if (record.getR14_cer_of_depo() != null) {
							R14cell16.setCellValue(record.getR14_cer_of_depo().doubleValue());
							R14cell16.setCellStyle(numberStyle);
						} else {
							R14cell16.setCellValue("");
							R14cell16.setCellStyle(textStyle);
						}

// R14 Col S
						Cell R14cell18 = row.createCell(18);
						if (record.getR14_pula_equivalent() != null) {
							R14cell18.setCellValue(record.getR14_pula_equivalent().doubleValue());
							R14cell18.setCellStyle(numberStyle);
						} else {
							R14cell18.setCellValue("");
							R14cell18.setCellStyle(textStyle);
						}

// R14 Col T
						Cell R14cell19 = row.createCell(19);
						if (record.getR14_avg_pula_equivalent() != null) {
							R14cell19.setCellValue(record.getR14_avg_pula_equivalent().doubleValue());
							R14cell19.setCellStyle(numberStyle);
						} else {
							R14cell19.setCellValue("");
							R14cell19.setCellStyle(textStyle);
						}

// R15 Col B
						row = sheet.getRow(14);
						Cell R15cell1 = row.createCell(1);
						if (record.getR15_ex_rate_buy() != null) {
							R15cell1.setCellValue(record.getR15_ex_rate_buy().doubleValue());
							R15cell1.setCellStyle(rateStyle);
						} else {
							R15cell1.setCellValue("");
							R15cell1.setCellStyle(textStyle);
						}

// R15 Col C
						Cell R15cell2 = row.createCell(2);
						if (record.getR15_ex_rate_mid() != null) {
							R15cell2.setCellValue(record.getR15_ex_rate_mid().doubleValue());
							R15cell2.setCellStyle(rateStyle);
						} else {
							R15cell2.setCellValue("");
							R15cell2.setCellStyle(textStyle);
						}

// R15 Col D
						Cell R15cell3 = row.createCell(3);
						if (record.getR15_ex_rate_sell() != null) {
							R15cell3.setCellValue(record.getR15_ex_rate_sell().doubleValue());
							R15cell3.setCellStyle(rateStyle);
						} else {
							R15cell3.setCellValue("");
							R15cell3.setCellStyle(textStyle);
						}

// R15 Col E
						Cell R15cell4 = row.createCell(4);
						if (record.getR15_current() != null) {
							R15cell4.setCellValue(record.getR15_current().doubleValue());
							R15cell4.setCellStyle(numberStyle);
						} else {
							R15cell4.setCellValue("");
							R15cell1.setCellStyle(textStyle);
						}

// R15 Col F
						Cell R15cell5 = row.createCell(5);
						if (record.getR15_call() != null) {
							R15cell5.setCellValue(record.getR15_call().doubleValue());
							R15cell5.setCellStyle(numberStyle);
						} else {
							R15cell5.setCellValue("");
							R15cell5.setCellStyle(textStyle);
						}

// R15 Col G
						Cell R15cell6 = row.createCell(6);
						if (record.getR15_savings() != null) {
							R15cell6.setCellValue(record.getR15_savings().doubleValue());
							R15cell6.setCellStyle(numberStyle);
						} else {
							R15cell6.setCellValue("");
							R15cell6.setCellStyle(textStyle);

						}

// R15 Col H
						Cell R15cell7 = row.createCell(7);
						if (record.getR15_notice_0to31() != null) {
							R15cell7.setCellValue(record.getR15_notice_0to31().doubleValue());
							R15cell7.setCellStyle(numberStyle);
						} else {
							R15cell7.setCellValue("");
							R15cell7.setCellStyle(textStyle);

						}

// R15 Col I
						Cell R15cell8 = row.createCell(8);
						if (record.getR15_notice_32to88() != null) {
							R15cell8.setCellValue(record.getR15_notice_32to88().doubleValue());
							R15cell8.setCellStyle(numberStyle);
						} else {
							R15cell8.setCellValue("");
							R15cell8.setCellStyle(textStyle);
						}

// R15 Col J
						Cell R15cell9 = row.createCell(9);
						if (record.getR15_fix_depo_91_day_depo() != null) {
							R15cell9.setCellValue(record.getR15_fix_depo_91_day_depo().doubleValue());
							R15cell9.setCellStyle(numberStyle);
						} else {
							R15cell9.setCellValue("");
							R15cell9.setCellStyle(textStyle);
						}

// R15 Col K
						Cell R15cell10 = row.createCell(10);
						if (record.getR15_fix_depo_1to2() != null) {
							R15cell10.setCellValue(record.getR15_fix_depo_1to2().doubleValue());
							R15cell10.setCellStyle(numberStyle);
						} else {
							R15cell10.setCellValue("");
							R15cell10.setCellStyle(textStyle);
						}

// R15 Col L
						Cell R15cell11 = row.createCell(11);
						if (record.getR15_fix_depo_4to6() != null) {
							R15cell11.setCellValue(record.getR15_fix_depo_4to6().doubleValue());
							R15cell11.setCellStyle(numberStyle);
						} else {
							R15cell11.setCellValue("");
							R15cell11.setCellStyle(textStyle);
						}

// R15 Col M
						Cell R15cell12 = row.createCell(12);
						if (record.getR15_fix_depo_7to12() != null) {
							R15cell12.setCellValue(record.getR15_fix_depo_7to12().doubleValue());
							R15cell12.setCellStyle(numberStyle);
						} else {
							R15cell12.setCellValue("");
							R15cell12.setCellStyle(textStyle);
						}

// R15 Col N
						Cell R15cell13 = row.createCell(13);
						if (record.getR15_fix_depo_13to18() != null) {
							R15cell13.setCellValue(record.getR15_fix_depo_13to18().doubleValue());
							R15cell13.setCellStyle(numberStyle);
						} else {
							R15cell13.setCellValue("");
							R15cell13.setCellStyle(textStyle);
						}

// R15 Col O
						Cell R15cell14 = row.createCell(14);
						if (record.getR15_fix_depo_19to24() != null) {
							R15cell14.setCellValue(record.getR15_fix_depo_19to24().doubleValue());
							R15cell14.setCellStyle(numberStyle);
						} else {
							R15cell14.setCellValue("");
							R15cell14.setCellStyle(textStyle);
						}

// R15 Col P
						Cell R15cell15 = row.createCell(15);
						if (record.getR15_fix_depo_over24() != null) {
							R15cell15.setCellValue(record.getR15_fix_depo_over24().doubleValue());
							R15cell15.setCellStyle(numberStyle);
						} else {
							R15cell15.setCellValue("");
							R15cell15.setCellStyle(textStyle);
						}

// R15 Col Q
						Cell R15cell16 = row.createCell(16);
						if (record.getR15_cer_of_depo() != null) {
							R15cell16.setCellValue(record.getR15_cer_of_depo().doubleValue());
							R15cell16.setCellStyle(numberStyle);
						} else {
							R15cell16.setCellValue("");
							R15cell16.setCellStyle(textStyle);
						}

// R15 Col S
						Cell R15cell18 = row.createCell(18);
						if (record.getR15_pula_equivalent() != null) {
							R15cell18.setCellValue(record.getR15_pula_equivalent().doubleValue());
							R15cell18.setCellStyle(numberStyle);
						} else {
							R15cell18.setCellValue("");
							R15cell18.setCellStyle(textStyle);
						}

// R15 Col T
						Cell R15cell19 = row.createCell(19);
						if (record.getR15_avg_pula_equivalent() != null) {
							R15cell19.setCellValue(record.getR15_avg_pula_equivalent().doubleValue());
							R15cell19.setCellStyle(numberStyle);
						} else {
							R15cell19.setCellValue("");
							R15cell19.setCellStyle(textStyle);
						}

// R16 Col B
						row = sheet.getRow(15);
						Cell R16cell1 = row.createCell(1);
						if (record.getR16_ex_rate_buy() != null) {
							R16cell1.setCellValue(record.getR16_ex_rate_buy().doubleValue());
							R16cell1.setCellStyle(rateStyle);
						} else {
							R16cell1.setCellValue("");
							R16cell1.setCellStyle(textStyle);
						}

// R16 Col C
						Cell R16cell2 = row.createCell(2);
						if (record.getR16_ex_rate_mid() != null) {
							R16cell2.setCellValue(record.getR16_ex_rate_mid().doubleValue());
							R16cell2.setCellStyle(rateStyle);
						} else {
							R16cell2.setCellValue("");
							R16cell2.setCellStyle(textStyle);
						}

// R16 Col D
						Cell R16cell3 = row.createCell(3);
						if (record.getR16_ex_rate_sell() != null) {
							R16cell3.setCellValue(record.getR16_ex_rate_sell().doubleValue());
							R16cell3.setCellStyle(rateStyle);
						} else {
							R16cell3.setCellValue("");
							R16cell3.setCellStyle(textStyle);
						}

// R16 Col E
						Cell R16cell4 = row.createCell(4);
						if (record.getR16_current() != null) {
							R16cell4.setCellValue(record.getR16_current().doubleValue());
							R16cell4.setCellStyle(numberStyle);
						} else {
							R16cell4.setCellValue("");
							R16cell1.setCellStyle(textStyle);
						}

// R16 Col F
						Cell R16cell5 = row.createCell(5);
						if (record.getR16_call() != null) {
							R16cell5.setCellValue(record.getR16_call().doubleValue());
							R16cell5.setCellStyle(numberStyle);
						} else {
							R16cell5.setCellValue("");
							R16cell5.setCellStyle(textStyle);
						}

// R16 Col G
						Cell R16cell6 = row.createCell(6);
						if (record.getR16_savings() != null) {
							R16cell6.setCellValue(record.getR16_savings().doubleValue());
							R16cell6.setCellStyle(numberStyle);
						} else {
							R16cell6.setCellValue("");
							R16cell6.setCellStyle(textStyle);

						}

// R16 Col H
						Cell R16cell7 = row.createCell(7);
						if (record.getR16_notice_0to31() != null) {
							R16cell7.setCellValue(record.getR16_notice_0to31().doubleValue());
							R16cell7.setCellStyle(numberStyle);
						} else {
							R16cell7.setCellValue("");
							R16cell7.setCellStyle(textStyle);

						}

// R16 Col I
						Cell R16cell8 = row.createCell(8);
						if (record.getR16_notice_32to88() != null) {
							R16cell8.setCellValue(record.getR16_notice_32to88().doubleValue());
							R16cell8.setCellStyle(numberStyle);
						} else {
							R16cell8.setCellValue("");
							R16cell8.setCellStyle(textStyle);
						}

// R16 Col J
						Cell R16cell9 = row.createCell(9);
						if (record.getR16_fix_depo_91_day_depo() != null) {
							R16cell9.setCellValue(record.getR16_fix_depo_91_day_depo().doubleValue());
							R16cell9.setCellStyle(numberStyle);
						} else {
							R16cell9.setCellValue("");
							R16cell9.setCellStyle(textStyle);
						}

// R16 Col K
						Cell R16cell10 = row.createCell(10);
						if (record.getR16_fix_depo_1to2() != null) {
							R16cell10.setCellValue(record.getR16_fix_depo_1to2().doubleValue());
							R16cell10.setCellStyle(numberStyle);
						} else {
							R16cell10.setCellValue("");
							R16cell10.setCellStyle(textStyle);
						}

// R16 Col L
						Cell R16cell11 = row.createCell(11);
						if (record.getR16_fix_depo_4to6() != null) {
							R16cell11.setCellValue(record.getR16_fix_depo_4to6().doubleValue());
							R16cell11.setCellStyle(numberStyle);
						} else {
							R16cell11.setCellValue("");
							R16cell11.setCellStyle(textStyle);
						}

// R16 Col M
						Cell R16cell12 = row.createCell(12);
						if (record.getR16_fix_depo_7to12() != null) {
							R16cell12.setCellValue(record.getR16_fix_depo_7to12().doubleValue());
							R16cell12.setCellStyle(numberStyle);
						} else {
							R16cell12.setCellValue("");
							R16cell12.setCellStyle(textStyle);
						}

// R16 Col N
						Cell R16cell13 = row.createCell(13);
						if (record.getR16_fix_depo_13to18() != null) {
							R16cell13.setCellValue(record.getR16_fix_depo_13to18().doubleValue());
							R16cell13.setCellStyle(numberStyle);
						} else {
							R16cell13.setCellValue("");
							R16cell13.setCellStyle(textStyle);
						}

// R16 Col O
						Cell R16cell14 = row.createCell(14);
						if (record.getR16_fix_depo_19to24() != null) {
							R16cell14.setCellValue(record.getR16_fix_depo_19to24().doubleValue());
							R16cell14.setCellStyle(numberStyle);
						} else {
							R16cell14.setCellValue("");
							R16cell14.setCellStyle(textStyle);
						}

// R16 Col P
						Cell R16cell15 = row.createCell(15);
						if (record.getR16_fix_depo_over24() != null) {
							R16cell15.setCellValue(record.getR16_fix_depo_over24().doubleValue());
							R16cell15.setCellStyle(numberStyle);
						} else {
							R16cell15.setCellValue("");
							R16cell15.setCellStyle(textStyle);

						}

// R16 Col Q
						Cell R16cell16 = row.createCell(16);
						if (record.getR16_cer_of_depo() != null) {
							R16cell16.setCellValue(record.getR16_cer_of_depo().doubleValue());
							R16cell16.setCellStyle(numberStyle);
						} else {
							R16cell16.setCellValue("");
							R16cell16.setCellStyle(textStyle);
						}

// R16 Col S
						Cell R16cell18 = row.createCell(18);
						if (record.getR16_pula_equivalent() != null) {
							R16cell18.setCellValue(record.getR16_pula_equivalent().doubleValue());
							R16cell18.setCellStyle(numberStyle);
						} else {
							R16cell18.setCellValue("");
							R16cell18.setCellStyle(textStyle);
						}

// R16 Col T
						Cell R16cell19 = row.createCell(19);
						if (record.getR16_avg_pula_equivalent() != null) {
							R16cell19.setCellValue(record.getR16_avg_pula_equivalent().doubleValue());
							R16cell19.setCellStyle(numberStyle);
						} else {
							R16cell19.setCellValue("");
							R16cell19.setCellStyle(textStyle);
						}

// R17 Col B
						row = sheet.getRow(16);
						Cell R17cell1 = row.createCell(1);
						if (record.getR17_ex_rate_buy() != null) {
							R17cell1.setCellValue(record.getR17_ex_rate_buy().doubleValue());
							R17cell1.setCellStyle(numberStyle);
						} else {
							R17cell1.setCellValue("");
							R17cell1.setCellStyle(textStyle);
						}

// R17 Col C
						Cell R17cell2 = row.createCell(2);
						if (record.getR17_ex_rate_mid() != null) {
							R17cell2.setCellValue(record.getR17_ex_rate_mid().doubleValue());
							R17cell2.setCellStyle(numberStyle);
						} else {
							R17cell2.setCellValue("");
							R17cell2.setCellStyle(textStyle);
						}

// R17 Col D
						Cell R17cell3 = row.createCell(3);
						if (record.getR17_ex_rate_sell() != null) {
							R17cell3.setCellValue(record.getR17_ex_rate_sell().doubleValue());
							R17cell3.setCellStyle(numberStyle);
						} else {
							R17cell3.setCellValue("");
							R17cell3.setCellStyle(textStyle);
						}

// R18 Col B
						row = sheet.getRow(17);
						Cell R18cell1 = row.createCell(1);
						if (record.getR18_ex_rate_buy() != null) {
							R18cell1.setCellValue(record.getR18_ex_rate_buy().doubleValue());
							R18cell1.setCellStyle(numberStyle);
						} else {
							R18cell1.setCellValue("");
							R18cell1.setCellStyle(textStyle);
						}

// R18 Col C
						Cell R18cell2 = row.createCell(2);
						if (record.getR18_ex_rate_mid() != null) {
							R18cell2.setCellValue(record.getR18_ex_rate_mid().doubleValue());
							R18cell2.setCellStyle(numberStyle);
						} else {
							R18cell2.setCellValue("");
							R18cell2.setCellStyle(textStyle);
						}

// R18 Col D
						Cell R18cell3 = row.createCell(3);
						if (record.getR18_ex_rate_sell() != null) {
							R18cell3.setCellValue(record.getR18_ex_rate_sell().doubleValue());
							R18cell3.setCellStyle(numberStyle);
						} else {
							R18cell3.setCellValue("");
							R18cell3.setCellStyle(textStyle);
						}

// R18 Col E
						Cell R18cell4 = row.createCell(4);
						if (record.getR18_current() != null) {
							R18cell4.setCellValue(record.getR18_current().doubleValue());
							R18cell4.setCellStyle(numberStyle);
						} else {
							R18cell4.setCellValue("");
							R18cell1.setCellStyle(textStyle);
						}

// R18 Col F
						Cell R18cell5 = row.createCell(5);
						if (record.getR18_call() != null) {
							R18cell5.setCellValue(record.getR18_call().doubleValue());
							R18cell5.setCellStyle(numberStyle);
						} else {
							R18cell5.setCellValue("");
							R18cell5.setCellStyle(textStyle);
						}

// R18 Col G
						Cell R18cell6 = row.createCell(6);
						if (record.getR18_savings() != null) {
							R18cell6.setCellValue(record.getR18_savings().doubleValue());
							R18cell6.setCellStyle(numberStyle);
						} else {
							R18cell6.setCellValue("");
							R18cell6.setCellStyle(textStyle);

						}

// R18 Col H
						Cell R18cell7 = row.createCell(7);
						if (record.getR18_notice_0to31() != null) {
							R18cell7.setCellValue(record.getR18_notice_0to31().doubleValue());
							R18cell7.setCellStyle(numberStyle);
						} else {
							R18cell7.setCellValue("");
							R18cell7.setCellStyle(textStyle);

						}

// R18 Col I
						Cell R18cell8 = row.createCell(8);
						if (record.getR18_notice_32to88() != null) {
							R18cell8.setCellValue(record.getR18_notice_32to88().doubleValue());
							R18cell8.setCellStyle(numberStyle);
						} else {
							R18cell8.setCellValue("");
							R18cell8.setCellStyle(textStyle);
						}

// R18 Col J
						Cell R18cell9 = row.createCell(9);
						if (record.getR18_fix_depo_91_day_depo() != null) {
							R18cell9.setCellValue(record.getR18_fix_depo_91_day_depo().doubleValue());
							R18cell9.setCellStyle(numberStyle);
						} else {
							R18cell9.setCellValue("");
							R18cell9.setCellStyle(textStyle);
						}

// R18 Col K
						Cell R18cell10 = row.createCell(10);
						if (record.getR18_fix_depo_1to2() != null) {
							R18cell10.setCellValue(record.getR18_fix_depo_1to2().doubleValue());
							R18cell10.setCellStyle(numberStyle);
						} else {
							R18cell10.setCellValue("");
							R18cell10.setCellStyle(textStyle);
						}

// R18 Col L
						Cell R18cell11 = row.createCell(11);
						if (record.getR18_fix_depo_4to6() != null) {
							R18cell11.setCellValue(record.getR18_fix_depo_4to6().doubleValue());
							R18cell11.setCellStyle(numberStyle);
						} else {
							R18cell11.setCellValue("");
							R18cell11.setCellStyle(textStyle);
						}

// R18 Col M
						Cell R18cell12 = row.createCell(12);
						if (record.getR18_fix_depo_7to12() != null) {
							R18cell12.setCellValue(record.getR18_fix_depo_7to12().doubleValue());
							R18cell12.setCellStyle(numberStyle);
						} else {
							R18cell12.setCellValue("");
							R18cell12.setCellStyle(textStyle);
						}

// R18 Col N
						Cell R18cell13 = row.createCell(13);
						if (record.getR18_fix_depo_13to18() != null) {
							R18cell13.setCellValue(record.getR18_fix_depo_13to18().doubleValue());
							R18cell13.setCellStyle(numberStyle);
						} else {
							R18cell13.setCellValue("");
							R18cell13.setCellStyle(textStyle);
						}

// R18 Col O
						Cell R18cell14 = row.createCell(14);
						if (record.getR18_fix_depo_19to24() != null) {
							R18cell14.setCellValue(record.getR18_fix_depo_19to24().doubleValue());
							R18cell14.setCellStyle(numberStyle);
						} else {
							R18cell14.setCellValue("");
							R18cell14.setCellStyle(textStyle);
						}

// R18 Col P
						Cell R18cell15 = row.createCell(15);
						if (record.getR18_fix_depo_over24() != null) {
							R18cell15.setCellValue(record.getR18_fix_depo_over24().doubleValue());
							R18cell15.setCellStyle(numberStyle);
						} else {
							R18cell15.setCellValue("");
							R18cell15.setCellStyle(textStyle);
						}

// R18 Col Q
						Cell R18cell16 = row.createCell(16);
						if (record.getR18_cer_of_depo() != null) {
							R18cell16.setCellValue(record.getR18_cer_of_depo().doubleValue());
							R18cell16.setCellStyle(numberStyle);
						} else {
							R18cell16.setCellValue("");
							R18cell16.setCellStyle(textStyle);
						}
// R18 Col R
						Cell R18cell17 = row.createCell(17);
						if (record.getR18_total() != null) {
							R18cell17.setCellValue(record.getR18_total().doubleValue());
							R18cell17.setCellStyle(numberStyle);
						} else {
							R18cell17.setCellValue("");
							R18cell17.setCellStyle(textStyle);
						}
// R18 Col S
						Cell R18cell18 = row.createCell(18);
						if (record.getR18_pula_equivalent() != null) {
							R18cell18.setCellValue(record.getR18_pula_equivalent().doubleValue());
							R18cell18.setCellStyle(numberStyle);
						} else {
							R18cell18.setCellValue("");
							R18cell18.setCellStyle(textStyle);
						}
// R18 Col S
						Cell R18cell19 = row.createCell(19);
						if (record.getR18_avg_pula_equivalent() != null) {
							R18cell19.setCellValue(record.getR18_avg_pula_equivalent().doubleValue());
							R18cell18.setCellStyle(numberStyle);
						} else {
							R18cell19.setCellValue("");
							R18cell19.setCellStyle(textStyle);
						}

//Entity 2
// R28 Col B
						row = sheet.getRow(27);
						Cell R28cell1 = row.createCell(1);
						if (record.getR28_import() != null) {
							R28cell1.setCellValue(record.getR28_import().doubleValue());
							R28cell1.setCellStyle(numberStyle);
						} else {
							R28cell1.setCellValue("");
							R28cell1.setCellStyle(textStyle);
						}
// R28 Col C
						Cell R28cell2 = row.createCell(2);
						if (record.getR28_investment() != null) {
							R28cell2.setCellValue(record.getR28_investment().doubleValue());
							R28cell2.setCellStyle(numberStyle);
						} else {
							R28cell2.setCellValue("");
							R28cell2.setCellStyle(textStyle);
						}
// R28 Col D
						Cell R28cell3 = row.createCell(3);
						if (record.getR28_other() != null) {
							R28cell3.setCellValue(record.getR28_other().doubleValue());
							R28cell3.setCellStyle(numberStyle);
						} else {
							R28cell3.setCellValue("");
							R28cell3.setCellStyle(textStyle);
						}
// R29 Col B
						row = sheet.getRow(28);
						Cell R29cell1 = row.createCell(1);
						if (record.getR29_import() != null) {
							R29cell1.setCellValue(record.getR29_import().doubleValue());
							R29cell1.setCellStyle(numberStyle);
						} else {
							R29cell1.setCellValue("");
							R29cell1.setCellStyle(textStyle);
						}
// R29 Col C
						Cell R29cell2 = row.createCell(2);
						if (record.getR29_investment() != null) {
							R29cell2.setCellValue(record.getR29_investment().doubleValue());
							R29cell2.setCellStyle(numberStyle);
						} else {
							R29cell2.setCellValue("");
							R29cell2.setCellStyle(textStyle);
						}
// R29 Col D
						Cell R29cell3 = row.createCell(3);
						if (record.getR29_other() != null) {
							R29cell3.setCellValue(record.getR29_other().doubleValue());
							R29cell3.setCellStyle(numberStyle);
						} else {
							R29cell3.setCellValue("");
							R29cell3.setCellStyle(textStyle);
						}

// R30 Col B
						row = sheet.getRow(29);
						Cell R30cell1 = row.createCell(1);
						if (record.getR30_import() != null) {
							R30cell1.setCellValue(record.getR30_import().doubleValue());
							R30cell1.setCellStyle(numberStyle);
						} else {
							R30cell1.setCellValue("");
							R30cell1.setCellStyle(textStyle);
						}
// R30 Col C
						Cell R30cell2 = row.createCell(2);
						if (record.getR30_investment() != null) {
							R30cell2.setCellValue(record.getR30_investment().doubleValue());
							R30cell2.setCellStyle(numberStyle);
						} else {
							R30cell2.setCellValue("");
							R30cell2.setCellStyle(textStyle);
						}
// R30 Col D
						Cell R30cell3 = row.createCell(3);
						if (record.getR30_other() != null) {
							R30cell3.setCellValue(record.getR30_other().doubleValue());
							R30cell3.setCellStyle(numberStyle);
						} else {
							R30cell3.setCellValue("");
							R30cell3.setCellStyle(textStyle);
						}
// R31 Col B
						row = sheet.getRow(30);
						Cell R31cell1 = row.createCell(1);
						if (record.getR31_import() != null) {
							R31cell1.setCellValue(record.getR31_import().doubleValue());
							R31cell1.setCellStyle(numberStyle);
						} else {
							R31cell1.setCellValue("");
							R31cell1.setCellStyle(textStyle);
						}
// R31 Col C
						Cell R31cell2 = row.createCell(2);
						if (record.getR31_investment() != null) {
							R31cell2.setCellValue(record.getR31_investment().doubleValue());
							R31cell2.setCellStyle(numberStyle);
						} else {
							R31cell2.setCellValue("");
							R31cell2.setCellStyle(textStyle);
						}
// R31 Col D
						Cell R31cell3 = row.createCell(3);
						if (record.getR31_other() != null) {
							R31cell3.setCellValue(record.getR31_other().doubleValue());
							R31cell3.setCellStyle(numberStyle);
						} else {
							R31cell3.setCellValue("");
							R31cell3.setCellStyle(textStyle);
						}
// R32 Col B
						row = sheet.getRow(31);
						Cell R32cell1 = row.createCell(1);
						if (record.getR32_import() != null) {
							R32cell1.setCellValue(record.getR32_import().doubleValue());
							R32cell1.setCellStyle(numberStyle);
						} else {
							R32cell1.setCellValue("");
							R32cell1.setCellStyle(textStyle);
						}
// R32 Col C
						Cell R32cell2 = row.createCell(2);
						if (record.getR32_investment() != null) {
							R32cell2.setCellValue(record.getR32_investment().doubleValue());
							R32cell2.setCellStyle(numberStyle);
						} else {
							R32cell2.setCellValue("");
							R32cell2.setCellStyle(textStyle);
						}
// R32 Col D
						Cell R32cell3 = row.createCell(3);
						if (record.getR32_other() != null) {
							R32cell3.setCellValue(record.getR32_other().doubleValue());
							R32cell3.setCellStyle(numberStyle);
						} else {
							R32cell3.setCellValue("");
							R32cell3.setCellStyle(textStyle);
						}
//// R33 Col B
//						row = sheet.getRow(32);
//						Cell R33cell1 = row.createCell(1);
//						if (record.getR33_import() != null) {
//							R33cell1.setCellValue(record.getR33_import().doubleValue());
//							R33cell1.setCellStyle(numberStyle);
//						} else {
//							R33cell1.setCellValue("");
//							R33cell1.setCellStyle(textStyle);
//						}
//// R33 Col C
//						Cell R33cell2 = row.createCell(2);
//						if (record.getR33_investment() != null) {
//							R33cell2.setCellValue(record.getR33_investment().doubleValue());
//							R33cell2.setCellStyle(numberStyle);
//						} else {
//							R33cell2.setCellValue("");
//							R33cell2.setCellStyle(textStyle);
//						}
//// R33 Col D
//						Cell R33cell3 = row.createCell(3);
//						if (record.getR33_other() != null) {
//							R33cell3.setCellValue(record.getR33_other().doubleValue());
//							R33cell3.setCellStyle(numberStyle);
//						} else {
//							R33cell3.setCellValue("");
//							R33cell3.setCellStyle(textStyle);
//						}

//Entity 3

						row = sheet.getRow(27);
						Cell R28cell1e3 = row.createCell(8);
						if (record.getR28_residents() != null) {
							R28cell1e3.setCellValue(record.getR28_residents().doubleValue());
							R28cell1e3.setCellStyle(numberStyle);
						} else {
							R28cell1e3.setCellValue("");
							R28cell1e3.setCellStyle(textStyle);
						}
// R28 Col C
						Cell R28cell2e3 = row.createCell(10);
						if (record.getR28_non_residents() != null) {
							R28cell2e3.setCellValue(record.getR28_non_residents().doubleValue());
							R28cell2e3.setCellStyle(numberStyle);
						} else {
							R28cell2e3.setCellValue("");
							R28cell2e3.setCellStyle(textStyle);
						}
// R29 Col B
						row = sheet.getRow(28);
						Cell R29cell1e3 = row.createCell(8);
						if (record.getR29_residents() != null) {
							R29cell1e3.setCellValue(record.getR29_residents().doubleValue());
							R29cell1e3.setCellStyle(numberStyle);
						} else {
							R29cell1e3.setCellValue("");
							R29cell1e3.setCellStyle(textStyle);
						}
// R29 Col C
						Cell R29cell2e3 = row.createCell(10);
						if (record.getR29_non_residents() != null) {
							R29cell2e3.setCellValue(record.getR29_non_residents().doubleValue());
							R29cell2e3.setCellStyle(numberStyle);
						} else {
							R29cell2e3.setCellValue("");
							R29cell2e3.setCellStyle(textStyle);
						}
// R30 Col B
						row = sheet.getRow(29);
						Cell R30cell1e3 = row.createCell(8);
						if (record.getR30_residents() != null) {
							R30cell1e3.setCellValue(record.getR30_residents().doubleValue());
							R30cell1e3.setCellStyle(numberStyle);
						} else {
							R30cell1e3.setCellValue("");
							R30cell1e3.setCellStyle(textStyle);
						}
// R30 Col C
						Cell R30cell2e3 = row.createCell(10);
						if (record.getR30_non_residents() != null) {
							R30cell2e3.setCellValue(record.getR30_non_residents().doubleValue());
							R30cell2e3.setCellStyle(numberStyle);
						} else {
							R30cell2e3.setCellValue("");
							R30cell2e3.setCellStyle(textStyle);
						}
// R31 Col B
						row = sheet.getRow(30);
						Cell R31cell1e3 = row.createCell(8);
						if (record.getR31_residents() != null) {
							R31cell1e3.setCellValue(record.getR31_residents().doubleValue());
							R31cell1e3.setCellStyle(numberStyle);
						} else {
							R31cell1e3.setCellValue("");
							R31cell1e3.setCellStyle(textStyle);
						}
// R31 Col C
						Cell R31cell2e3 = row.createCell(10);
						if (record.getR31_non_residents() != null) {
							R31cell2e3.setCellValue(record.getR31_non_residents().doubleValue());
							R31cell2e3.setCellStyle(numberStyle);
						} else {
							R31cell2e3.setCellValue("");
							R31cell2e3.setCellStyle(textStyle);
						}

// R32 Col B
						row = sheet.getRow(31);
						Cell R32cell1e3 = row.createCell(8);
						if (record.getR32_residents() != null) {
							R32cell1e3.setCellValue(record.getR32_residents().doubleValue());
							R32cell1e3.setCellStyle(numberStyle);
						} else {
							R32cell1e3.setCellValue("");
							R32cell1e3.setCellStyle(textStyle);
						}
// R32 Col C
						Cell R32cell2e3 = row.createCell(10);
						if (record.getR32_non_residents() != null) {
							R32cell2e3.setCellValue(record.getR32_non_residents().doubleValue());
							R32cell2e3.setCellStyle(numberStyle);
						} else {
							R32cell2e3.setCellValue("");
							R32cell2e3.setCellStyle(textStyle);
						}
//// R33 Col B
//						row = sheet.getRow(32);
//						Cell R33cell1e3 = row.createCell(8);
//						if (record.getR33_residents() != null) {
//							R33cell1e3.setCellValue(record.getR33_residents().doubleValue());
//							R33cell1e3.setCellStyle(numberStyle);
//						} else {
//							R33cell1e3.setCellValue("");
//							R33cell1e3.setCellStyle(textStyle);
//						}
//// R33 Col C
//						Cell R33cell2e3 = row.createCell(10);
//						if (record.getR33_non_residents() != null) {
//							R33cell2e3.setCellValue(record.getR33_non_residents().doubleValue());
//							R33cell2e3.setCellStyle(numberStyle);
//						} else {
//							R33cell2e3.setCellValue("");
//							R33cell2e3.setCellStyle(textStyle);
//						}

					}
					workbook.setForceFormulaRecalculation(true);
				} else {

				}

				// Write the final workbook content to the in-memory stream.
				workbook.write(out);

				logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());
				ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
				if (attrs != null) {
					HttpServletRequest request = attrs.getRequest();
					String userid = (String) request.getSession().getAttribute("USERID");
					auditService.createBusinessAudit(userid, "DOWNLOAD", "M_DEP3 EMAIL SUMMARY", null,
							"M_DEP3_SUMMARYTABLE");
				}
				return out.toByteArray();
			}
		}
	}

	// Archival format excel
	// ------------------------------
	// EXPORT ARCHIVAL SUMMARY TO EXCEL
	// ------------------------------
	public byte[] getExcelM_DEP3ARCHIVAL(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, String format, BigDecimal version) throws Exception {

		logger.info("Service: Starting Excel generation process in memory in Archival.");

		if ("email".equalsIgnoreCase(format) && version != null) {
			try {
				// Redirecting to Archival
				return BRRS_M_DEP3EmailArchivalExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		}

		List<M_DEP3_Archival_Summary_Entity> dataList = jdbcTemplate.query(
				"select * from BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY where REPORT_DATE = ? and REPORT_VERSION = ?",
				new Object[] { dateformat.parse(todate), version }, new M_DEP3_Archival_Summary_EntityRowMapper());

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for M_DEP3 report. Returning empty result.");
			return new byte[0];
		}

		String templateDir = env.getProperty("output.exportpathtemp");
		String templateFileName = filename;
		System.out.println(filename);
		Path templatePath = Paths.get(templateDir, templateFileName);
		System.out.println(templatePath);

		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

		if (!Files.exists(templatePath)) {
// This specific exception will be caught by the controller.
			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
		}
		if (!Files.isReadable(templatePath)) {
// A specific exception for permission errors.
			throw new SecurityException(
					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
		}

// This try-with-resources block is perfect. It guarantees all resources are
// closed automatically.
		try (InputStream templateInputStream = Files.newInputStream(templatePath);
				Workbook workbook = WorkbookFactory.create(templateInputStream);
				ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.getSheetAt(0);

// --- Style Definitions ---
			CreationHelper createHelper = workbook.getCreationHelper();

			CellStyle dateStyle = workbook.createCellStyle();
			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
			dateStyle.setBorderBottom(BorderStyle.THIN);
			dateStyle.setBorderTop(BorderStyle.THIN);
			dateStyle.setBorderLeft(BorderStyle.THIN);
			dateStyle.setBorderRight(BorderStyle.THIN);

			CellStyle textStyle = workbook.createCellStyle();
			textStyle.setBorderBottom(BorderStyle.THIN);
			textStyle.setBorderTop(BorderStyle.THIN);
			textStyle.setBorderLeft(BorderStyle.THIN);
			textStyle.setBorderRight(BorderStyle.THIN);

// Create the font
			Font font = workbook.createFont();
			font.setFontHeightInPoints((short) 8); // size 8
			font.setFontName("Arial");

			CellStyle numberStyle = workbook.createCellStyle();
// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
			numberStyle.setBorderBottom(BorderStyle.THIN);
			numberStyle.setBorderTop(BorderStyle.THIN);
			numberStyle.setBorderLeft(BorderStyle.THIN);
			numberStyle.setBorderRight(BorderStyle.THIN);
			numberStyle.setFont(font);
			// Exchange rates (Buy / Mid / Sell) are shown to 4 decimals
			CellStyle rateStyle = workbook.createCellStyle();
			rateStyle.cloneStyleFrom(numberStyle);
			rateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("0.0000"));
// --- End of Style Definitions ---
//NORMAL
			int startRow = 6;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {

					M_DEP3_Archival_Summary_Entity record = dataList.get(i);

					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					Cell R12Cell = row.createCell(1);

					if (record.getReportDate() != null) {

						R12Cell.setCellValue(record.getReportDate());

						R12Cell.setCellStyle(dateStyle);

					} else {

						R12Cell.setCellValue("");

						R12Cell.setCellStyle(textStyle);
					}
					row = sheet.getRow(10);
					// R11 Col B

					Cell R11cell1 = row.createCell(1);
					if (record.getR11_ex_rate_buy() != null) {
						R11cell1.setCellValue(record.getR11_ex_rate_buy().doubleValue());
						R11cell1.setCellStyle(rateStyle);
					} else {
						R11cell1.setCellValue("");
						R11cell1.setCellStyle(textStyle);
					}

// R11 Col C
					Cell R11cell2 = row.createCell(2);
					if (record.getR11_ex_rate_mid() != null) {
						R11cell2.setCellValue(record.getR11_ex_rate_mid().doubleValue());
						R11cell2.setCellStyle(rateStyle);
					} else {
						R11cell2.setCellValue("");
						R11cell2.setCellStyle(textStyle);
					}

// R11 Col D
					Cell R11cell3 = row.createCell(3);
					if (record.getR11_ex_rate_sell() != null) {
						R11cell3.setCellValue(record.getR11_ex_rate_sell().doubleValue());
						R11cell3.setCellStyle(rateStyle);
					} else {
						R11cell3.setCellValue("");
						R11cell3.setCellStyle(textStyle);
					}

// R11 Col E
					Cell R11cell4 = row.createCell(4);
					if (record.getR11_current() != null) {
						R11cell4.setCellValue(record.getR11_current().doubleValue());
						R11cell4.setCellStyle(numberStyle);
					} else {
						R11cell4.setCellValue("");
						R11cell1.setCellStyle(textStyle);
					}

// R11 Col F
					Cell R11cell5 = row.createCell(5);
					if (record.getR11_call() != null) {
						R11cell5.setCellValue(record.getR11_call().doubleValue());
						R11cell5.setCellStyle(numberStyle);
					} else {
						R11cell5.setCellValue("");
						R11cell5.setCellStyle(textStyle);
					}

// R11 Col G
					Cell R11cell6 = row.createCell(6);
					if (record.getR11_savings() != null) {
						R11cell6.setCellValue(record.getR11_savings().doubleValue());
						R11cell6.setCellStyle(numberStyle);
					} else {
						R11cell6.setCellValue("");
						R11cell6.setCellStyle(textStyle);

					}

// R11 Col H
					Cell R11cell7 = row.createCell(7);
					if (record.getR11_notice_0to31() != null) {
						R11cell7.setCellValue(record.getR11_notice_0to31().doubleValue());
						R11cell7.setCellStyle(numberStyle);
					} else {
						R11cell7.setCellValue("");
						R11cell7.setCellStyle(textStyle);

					}

// R11 Col I
					Cell R11cell8 = row.createCell(8);
					if (record.getR11_notice_32to88() != null) {
						R11cell8.setCellValue(record.getR11_notice_32to88().doubleValue());
						R11cell8.setCellStyle(numberStyle);
					} else {
						R11cell8.setCellValue("");
						R11cell8.setCellStyle(textStyle);
					}

// R11 Col J
					Cell R11cell9 = row.createCell(9);
					if (record.getR11_fix_depo_91_day_depo() != null) {
						R11cell9.setCellValue(record.getR11_fix_depo_91_day_depo().doubleValue());
						R11cell9.setCellStyle(numberStyle);
					} else {
						R11cell9.setCellValue("");
						R11cell9.setCellStyle(textStyle);
					}

// R11 Col K
					Cell R11cell10 = row.createCell(10);
					if (record.getR11_fix_depo_1to2() != null) {
						R11cell10.setCellValue(record.getR11_fix_depo_1to2().doubleValue());
						R11cell10.setCellStyle(numberStyle);
					} else {
						R11cell10.setCellValue("");
						R11cell10.setCellStyle(textStyle);
					}

// R11 Col L
					Cell R11cell11 = row.createCell(11);
					if (record.getR11_fix_depo_4to6() != null) {
						R11cell11.setCellValue(record.getR11_fix_depo_4to6().doubleValue());
						R11cell11.setCellStyle(numberStyle);
					} else {
						R11cell11.setCellValue("");
						R11cell11.setCellStyle(textStyle);
					}

// R11 Col M
					Cell R11cell12 = row.createCell(12);
					if (record.getR11_fix_depo_7to12() != null) {
						R11cell12.setCellValue(record.getR11_fix_depo_7to12().doubleValue());
						R11cell12.setCellStyle(numberStyle);
					} else {
						R11cell12.setCellValue("");
						R11cell12.setCellStyle(textStyle);
					}

// R11 Col N
					Cell R11cell13 = row.createCell(13);
					if (record.getR11_fix_depo_13to18() != null) {
						R11cell13.setCellValue(record.getR11_fix_depo_13to18().doubleValue());
						R11cell13.setCellStyle(numberStyle);
					} else {
						R11cell13.setCellValue("");
						R11cell13.setCellStyle(textStyle);
					}

// R11 Col O
					Cell R11cell14 = row.createCell(14);
					if (record.getR11_fix_depo_19to24() != null) {
						R11cell14.setCellValue(record.getR11_fix_depo_19to24().doubleValue());
						R11cell14.setCellStyle(numberStyle);
					} else {
						R11cell14.setCellValue("");
						R11cell14.setCellStyle(textStyle);
					}

// R11 Col P
					Cell R11cell15 = row.createCell(15);
					if (record.getR11_fix_depo_over24() != null) {
						R11cell15.setCellValue(record.getR11_fix_depo_over24().doubleValue());
						R11cell15.setCellStyle(numberStyle);
					} else {
						R11cell15.setCellValue("");
						R11cell15.setCellStyle(textStyle);
					}

// R11 Col Q
					Cell R11cell16 = row.createCell(16);
					if (record.getR11_cer_of_depo() != null) {
						R11cell16.setCellValue(record.getR11_cer_of_depo().doubleValue());
						R11cell16.setCellStyle(numberStyle);
					} else {
						R11cell16.setCellValue("");
						R11cell16.setCellStyle(textStyle);

					}

// R11 Col S
					Cell R11cell18 = row.createCell(18);
					if (record.getR11_pula_equivalent() != null) {
						R11cell18.setCellValue(record.getR11_pula_equivalent().doubleValue());
						R11cell18.setCellStyle(numberStyle);
					} else {
						R11cell18.setCellValue("");
						R11cell18.setCellStyle(textStyle);
					}

// R11 Col T
//					Cell R11cell19 = row.createCell(19);
//					if (record.getR11_avg_pula_equivalent() != null) {
//						R11cell19.setCellValue(record.getR11_avg_pula_equivalent().doubleValue());
//						R11cell19.setCellStyle(numberStyle);
//					} else {
//						R11cell19.setCellValue("");
//						R11cell19.setCellStyle(textStyle);
//					}
					row = sheet.getRow(11);
// R12 Col B
					Cell R12cell1 = row.createCell(1);
					if (record.getR12_ex_rate_buy() != null) {
						R12cell1.setCellValue(record.getR12_ex_rate_buy().doubleValue());
						R12cell1.setCellStyle(rateStyle);
					} else {
						R12cell1.setCellValue("");
						R12cell1.setCellStyle(textStyle);
					}

// R12 Col C
					Cell R12cell2 = row.createCell(2);
					if (record.getR12_ex_rate_mid() != null) {
						R12cell2.setCellValue(record.getR12_ex_rate_mid().doubleValue());
						R12cell2.setCellStyle(rateStyle);
					} else {
						R12cell2.setCellValue("");
						R12cell2.setCellStyle(textStyle);
					}

// R12 Col D
					Cell R12cell3 = row.createCell(3);
					if (record.getR12_ex_rate_sell() != null) {
						R12cell3.setCellValue(record.getR12_ex_rate_sell().doubleValue());
						R12cell3.setCellStyle(rateStyle);
					} else {
						R12cell3.setCellValue("");
						R12cell3.setCellStyle(textStyle);
					}

// R12 Col E
					Cell R12cell4 = row.createCell(4);
					if (record.getR12_current() != null) {
						R12cell4.setCellValue(record.getR12_current().doubleValue());
						R12cell4.setCellStyle(numberStyle);
					} else {
						R12cell4.setCellValue("");
						R12cell1.setCellStyle(textStyle);
					}

// R12 Col F
					Cell R12cell5 = row.createCell(5);
					if (record.getR12_call() != null) {
						R12cell5.setCellValue(record.getR12_call().doubleValue());
						R12cell5.setCellStyle(numberStyle);
					} else {
						R12cell5.setCellValue("");
						R12cell5.setCellStyle(textStyle);
					}

// R12 Col G
					Cell R12cell6 = row.createCell(6);
					if (record.getR12_savings() != null) {
						R12cell6.setCellValue(record.getR12_savings().doubleValue());
						R12cell6.setCellStyle(numberStyle);
					} else {
						R12cell6.setCellValue("");
						R12cell6.setCellStyle(textStyle);

					}

// R12 Col H
					Cell R12cell7 = row.createCell(7);
					if (record.getR12_notice_0to31() != null) {
						R12cell7.setCellValue(record.getR12_notice_0to31().doubleValue());
						R12cell7.setCellStyle(numberStyle);
					} else {
						R12cell7.setCellValue("");
						R12cell7.setCellStyle(textStyle);

					}

// R12 Col I
					Cell R12cell8 = row.createCell(8);
					if (record.getR12_notice_32to88() != null) {
						R12cell8.setCellValue(record.getR12_notice_32to88().doubleValue());
						R12cell8.setCellStyle(numberStyle);
					} else {
						R12cell8.setCellValue("");
						R12cell8.setCellStyle(textStyle);
					}

// R12 Col J
					Cell R12cell9 = row.createCell(9);
					if (record.getR12_fix_depo_91_day_depo() != null) {
						R12cell9.setCellValue(record.getR12_fix_depo_91_day_depo().doubleValue());
						R12cell9.setCellStyle(numberStyle);
					} else {
						R12cell9.setCellValue("");
						R12cell9.setCellStyle(textStyle);
					}

// R12 Col K
					Cell R12cell10 = row.createCell(10);
					if (record.getR12_fix_depo_1to2() != null) {
						R12cell10.setCellValue(record.getR12_fix_depo_1to2().doubleValue());
						R12cell10.setCellStyle(numberStyle);
					} else {
						R12cell10.setCellValue("");
						R12cell10.setCellStyle(textStyle);
					}

// R12 Col L
					Cell R12cell11 = row.createCell(11);
					if (record.getR12_fix_depo_4to6() != null) {
						R12cell11.setCellValue(record.getR12_fix_depo_4to6().doubleValue());
						R12cell11.setCellStyle(numberStyle);
					} else {
						R12cell11.setCellValue("");
						R12cell11.setCellStyle(textStyle);
					}

// R12 Col M
					Cell R12cell12 = row.createCell(12);
					if (record.getR12_fix_depo_7to12() != null) {
						R12cell12.setCellValue(record.getR12_fix_depo_7to12().doubleValue());
						R12cell12.setCellStyle(numberStyle);
					} else {
						R12cell12.setCellValue("");
						R12cell12.setCellStyle(textStyle);
					}

// R12 Col N
					Cell R12cell13 = row.createCell(13);
					if (record.getR12_fix_depo_13to18() != null) {
						R12cell13.setCellValue(record.getR12_fix_depo_13to18().doubleValue());
						R12cell13.setCellStyle(numberStyle);
					} else {
						R12cell13.setCellValue("");
						R12cell13.setCellStyle(textStyle);
					}

// R12 Col O
					Cell R12cell14 = row.createCell(14);
					if (record.getR12_fix_depo_19to24() != null) {
						R12cell14.setCellValue(record.getR12_fix_depo_19to24().doubleValue());
						R12cell14.setCellStyle(numberStyle);
					} else {
						R12cell14.setCellValue("");
						R12cell14.setCellStyle(textStyle);
					}

// R12 Col P
					Cell R12cell15 = row.createCell(15);
					if (record.getR12_fix_depo_over24() != null) {
						R12cell15.setCellValue(record.getR12_fix_depo_over24().doubleValue());
						R12cell15.setCellStyle(numberStyle);
					} else {
						R12cell15.setCellValue("");
						R12cell15.setCellStyle(textStyle);
					}

// R12 Col Q
					Cell R12cell16 = row.createCell(16);
					if (record.getR12_cer_of_depo() != null) {
						R12cell16.setCellValue(record.getR12_cer_of_depo().doubleValue());
						R12cell16.setCellStyle(numberStyle);
					} else {
						R12cell16.setCellValue("");
						R12cell16.setCellStyle(textStyle);
					}

// R12 Col S
					Cell R12cell18 = row.createCell(18);
					if (record.getR12_pula_equivalent() != null) {
						R12cell18.setCellValue(record.getR12_pula_equivalent().doubleValue());
						R12cell18.setCellStyle(numberStyle);
					} else {
						R12cell18.setCellValue("");
						R12cell18.setCellStyle(textStyle);
					}

// R12 Col T
//					Cell R12cell19 = row.createCell(19);
//					if (record.getR12_avg_pula_equivalent() != null) {
//						R12cell19.setCellValue(record.getR12_avg_pula_equivalent().doubleValue());
//						R12cell19.setCellStyle(numberStyle);
//					} else {
//						R12cell19.setCellValue("");
//						R12cell19.setCellStyle(textStyle);
//					}

// R13 Col B
					row = sheet.getRow(12);
					Cell R13cell1 = row.createCell(1);
					if (record.getR13_ex_rate_buy() != null) {
						R13cell1.setCellValue(record.getR13_ex_rate_buy().doubleValue());
						R13cell1.setCellStyle(rateStyle);
					} else {
						R13cell1.setCellValue("");
						R13cell1.setCellStyle(textStyle);
					}

// R13 Col C
					Cell R13cell2 = row.createCell(2);
					if (record.getR13_ex_rate_mid() != null) {
						R13cell2.setCellValue(record.getR13_ex_rate_mid().doubleValue());
						R13cell2.setCellStyle(rateStyle);
					} else {
						R13cell2.setCellValue("");
						R13cell2.setCellStyle(textStyle);
					}

// R13 Col D
					Cell R13cell3 = row.createCell(3);
					if (record.getR13_ex_rate_sell() != null) {
						R13cell3.setCellValue(record.getR13_ex_rate_sell().doubleValue());
						R13cell3.setCellStyle(rateStyle);
					} else {
						R13cell3.setCellValue("");
						R13cell3.setCellStyle(textStyle);
					}

// R13 Col E
					Cell R13cell4 = row.createCell(4);
					if (record.getR13_current() != null) {
						R13cell4.setCellValue(record.getR13_current().doubleValue());
						R13cell4.setCellStyle(numberStyle);
					} else {
						R13cell4.setCellValue("");
						R13cell1.setCellStyle(textStyle);
					}

// R13 Col F
					Cell R13cell5 = row.createCell(5);
					if (record.getR13_call() != null) {
						R13cell5.setCellValue(record.getR13_call().doubleValue());
						R13cell5.setCellStyle(numberStyle);
					} else {
						R13cell5.setCellValue("");
						R13cell5.setCellStyle(textStyle);
					}

// R13 Col G
					Cell R13cell6 = row.createCell(6);
					if (record.getR13_savings() != null) {
						R13cell6.setCellValue(record.getR13_savings().doubleValue());
						R13cell6.setCellStyle(numberStyle);
					} else {
						R13cell6.setCellValue("");
						R13cell6.setCellStyle(textStyle);

					}

// R13 Col H
					Cell R13cell7 = row.createCell(7);
					if (record.getR13_notice_0to31() != null) {
						R13cell7.setCellValue(record.getR13_notice_0to31().doubleValue());
						R13cell7.setCellStyle(numberStyle);
					} else {
						R13cell7.setCellValue("");
						R13cell7.setCellStyle(textStyle);

					}

// R13 Col I
					Cell R13cell8 = row.createCell(8);
					if (record.getR13_notice_32to88() != null) {
						R13cell8.setCellValue(record.getR13_notice_32to88().doubleValue());
						R13cell8.setCellStyle(numberStyle);
					} else {
						R13cell8.setCellValue("");
						R13cell8.setCellStyle(textStyle);
					}

// R13 Col J
					Cell R13cell9 = row.createCell(9);
					if (record.getR13_fix_depo_91_day_depo() != null) {
						R13cell9.setCellValue(record.getR13_fix_depo_91_day_depo().doubleValue());
						R13cell9.setCellStyle(numberStyle);
					} else {
						R13cell9.setCellValue("");
						R13cell9.setCellStyle(textStyle);
					}

// R13 Col K
					Cell R13cell10 = row.createCell(10);
					if (record.getR13_fix_depo_1to2() != null) {
						R13cell10.setCellValue(record.getR13_fix_depo_1to2().doubleValue());
						R13cell10.setCellStyle(numberStyle);
					} else {
						R13cell10.setCellValue("");
						R13cell10.setCellStyle(textStyle);
					}

// R13 Col L
					Cell R13cell11 = row.createCell(11);
					if (record.getR13_fix_depo_4to6() != null) {
						R13cell11.setCellValue(record.getR13_fix_depo_4to6().doubleValue());
						R13cell11.setCellStyle(numberStyle);
					} else {
						R13cell11.setCellValue("");
						R13cell11.setCellStyle(textStyle);
					}

// R13 Col M
					Cell R13cell12 = row.createCell(12);
					if (record.getR13_fix_depo_7to12() != null) {
						R13cell12.setCellValue(record.getR13_fix_depo_7to12().doubleValue());
						R13cell12.setCellStyle(numberStyle);
					} else {
						R13cell12.setCellValue("");
						R13cell12.setCellStyle(textStyle);
					}

// R13 Col N
					Cell R13cell13 = row.createCell(13);
					if (record.getR13_fix_depo_13to18() != null) {
						R13cell13.setCellValue(record.getR13_fix_depo_13to18().doubleValue());
						R13cell13.setCellStyle(numberStyle);
					} else {
						R13cell13.setCellValue("");
						R13cell13.setCellStyle(textStyle);
					}

// R13 Col O
					Cell R13cell14 = row.createCell(14);
					if (record.getR13_fix_depo_19to24() != null) {
						R13cell14.setCellValue(record.getR13_fix_depo_19to24().doubleValue());
						R13cell14.setCellStyle(numberStyle);
					} else {
						R13cell14.setCellValue("");
						R13cell14.setCellStyle(textStyle);
					}

// R13 Col P
					Cell R13cell15 = row.createCell(15);
					if (record.getR13_fix_depo_over24() != null) {
						R13cell15.setCellValue(record.getR13_fix_depo_over24().doubleValue());
						R13cell15.setCellStyle(numberStyle);
					} else {
						R13cell15.setCellValue("");
						R13cell15.setCellStyle(textStyle);
					}

// R13 Col Q
					Cell R13cell16 = row.createCell(16);
					if (record.getR13_cer_of_depo() != null) {
						R13cell16.setCellValue(record.getR13_cer_of_depo().doubleValue());
						R13cell16.setCellStyle(numberStyle);
					} else {
						R13cell16.setCellValue("");
						R13cell16.setCellStyle(textStyle);
					}

// R13 Col S
					Cell R13cell18 = row.createCell(18);
					if (record.getR13_pula_equivalent() != null) {
						R13cell18.setCellValue(record.getR13_pula_equivalent().doubleValue());
						R13cell18.setCellStyle(numberStyle);
					} else {
						R13cell18.setCellValue("");
						R13cell18.setCellStyle(textStyle);
					}

// R13 Col T
//					Cell R13cell19 = row.createCell(19);
//					if (record.getR13_avg_pula_equivalent() != null) {
//						R13cell19.setCellValue(record.getR13_avg_pula_equivalent().doubleValue());
//						R13cell19.setCellStyle(numberStyle);
//					} else {
//						R13cell19.setCellValue("");
//						R13cell19.setCellStyle(textStyle);
//					}

// R14 Col B
					row = sheet.getRow(13);
					Cell R14cell1 = row.createCell(1);
					if (record.getR14_ex_rate_buy() != null) {
						R14cell1.setCellValue(record.getR14_ex_rate_buy().doubleValue());
						R14cell1.setCellStyle(rateStyle);
					} else {
						R14cell1.setCellValue("");
						R14cell1.setCellStyle(textStyle);
					}

// R14 Col C
					Cell R14cell2 = row.createCell(2);
					if (record.getR14_ex_rate_mid() != null) {
						R14cell2.setCellValue(record.getR14_ex_rate_mid().doubleValue());
						R14cell2.setCellStyle(rateStyle);
					} else {
						R14cell2.setCellValue("");
						R14cell2.setCellStyle(textStyle);
					}

// R14 Col D
					Cell R14cell3 = row.createCell(3);
					if (record.getR14_ex_rate_sell() != null) {
						R14cell3.setCellValue(record.getR14_ex_rate_sell().doubleValue());
						R14cell3.setCellStyle(rateStyle);
					} else {
						R14cell3.setCellValue("");
						R14cell3.setCellStyle(textStyle);
					}

// R14 Col E
					Cell R14cell4 = row.createCell(4);
					if (record.getR14_current() != null) {
						R14cell4.setCellValue(record.getR14_current().doubleValue());
						R14cell4.setCellStyle(numberStyle);
					} else {
						R14cell4.setCellValue("");
						R14cell1.setCellStyle(textStyle);
					}

// R14 Col F
					Cell R14cell5 = row.createCell(5);
					if (record.getR14_call() != null) {
						R14cell5.setCellValue(record.getR14_call().doubleValue());
						R14cell5.setCellStyle(numberStyle);
					} else {
						R14cell5.setCellValue("");
						R14cell5.setCellStyle(textStyle);
					}

// R14 Col G
					Cell R14cell6 = row.createCell(6);
					if (record.getR14_savings() != null) {
						R14cell6.setCellValue(record.getR14_savings().doubleValue());
						R14cell6.setCellStyle(numberStyle);
					} else {
						R14cell6.setCellValue("");
						R14cell6.setCellStyle(textStyle);

					}

// R14 Col H
					Cell R14cell7 = row.createCell(7);
					if (record.getR14_notice_0to31() != null) {
						R14cell7.setCellValue(record.getR14_notice_0to31().doubleValue());
						R14cell7.setCellStyle(numberStyle);
					} else {
						R14cell7.setCellValue("");
						R14cell7.setCellStyle(textStyle);

					}

// R14 Col I
					Cell R14cell8 = row.createCell(8);
					if (record.getR14_notice_32to88() != null) {
						R14cell8.setCellValue(record.getR14_notice_32to88().doubleValue());
						R14cell8.setCellStyle(numberStyle);
					} else {
						R14cell8.setCellValue("");
						R14cell8.setCellStyle(textStyle);
					}

// R14 Col J
					Cell R14cell9 = row.createCell(9);
					if (record.getR14_fix_depo_91_day_depo() != null) {
						R14cell9.setCellValue(record.getR14_fix_depo_91_day_depo().doubleValue());
						R14cell9.setCellStyle(numberStyle);
					} else {
						R14cell9.setCellValue("");
						R14cell9.setCellStyle(textStyle);
					}

// R14 Col K
					Cell R14cell10 = row.createCell(10);
					if (record.getR14_fix_depo_1to2() != null) {
						R14cell10.setCellValue(record.getR14_fix_depo_1to2().doubleValue());
						R14cell10.setCellStyle(numberStyle);
					} else {
						R14cell10.setCellValue("");
						R14cell10.setCellStyle(textStyle);
					}

// R14 Col L
					Cell R14cell11 = row.createCell(11);
					if (record.getR14_fix_depo_4to6() != null) {
						R14cell11.setCellValue(record.getR14_fix_depo_4to6().doubleValue());
						R14cell11.setCellStyle(numberStyle);
					} else {
						R14cell11.setCellValue("");
						R14cell11.setCellStyle(textStyle);
					}

// R14 Col M
					Cell R14cell12 = row.createCell(12);
					if (record.getR14_fix_depo_7to12() != null) {
						R14cell12.setCellValue(record.getR14_fix_depo_7to12().doubleValue());
						R14cell12.setCellStyle(numberStyle);
					} else {
						R14cell12.setCellValue("");
						R14cell12.setCellStyle(textStyle);
					}

// R14 Col N
					Cell R14cell13 = row.createCell(13);
					if (record.getR14_fix_depo_13to18() != null) {
						R14cell13.setCellValue(record.getR14_fix_depo_13to18().doubleValue());
						R14cell13.setCellStyle(numberStyle);
					} else {
						R14cell13.setCellValue("");
						R14cell13.setCellStyle(textStyle);
					}

// R14 Col O
					Cell R14cell14 = row.createCell(14);
					if (record.getR14_fix_depo_19to24() != null) {
						R14cell14.setCellValue(record.getR14_fix_depo_19to24().doubleValue());
						R14cell14.setCellStyle(numberStyle);
					} else {
						R14cell14.setCellValue("");
						R14cell14.setCellStyle(textStyle);
					}

// R14 Col P
					Cell R14cell15 = row.createCell(15);
					if (record.getR14_fix_depo_over24() != null) {
						R14cell15.setCellValue(record.getR14_fix_depo_over24().doubleValue());
						R14cell15.setCellStyle(numberStyle);
					} else {
						R14cell15.setCellValue("");
						R14cell15.setCellStyle(textStyle);
					}

// R14 Col Q
					Cell R14cell16 = row.createCell(16);
					if (record.getR14_cer_of_depo() != null) {
						R14cell16.setCellValue(record.getR14_cer_of_depo().doubleValue());
						R14cell16.setCellStyle(numberStyle);
					} else {
						R14cell16.setCellValue("");
						R14cell16.setCellStyle(textStyle);
					}

// R14 Col S
					Cell R14cell18 = row.createCell(18);
					if (record.getR14_pula_equivalent() != null) {
						R14cell18.setCellValue(record.getR14_pula_equivalent().doubleValue());
						R14cell18.setCellStyle(numberStyle);
					} else {
						R14cell18.setCellValue("");
						R14cell18.setCellStyle(textStyle);
					}

// R14 Col T
//					Cell R14cell19 = row.createCell(19);
//					if (record.getR14_avg_pula_equivalent() != null) {
//						R14cell19.setCellValue(record.getR14_avg_pula_equivalent().doubleValue());
//						R14cell19.setCellStyle(numberStyle);
//					} else {
//						R14cell19.setCellValue("");
//						R14cell19.setCellStyle(textStyle);
//					}

// R15 Col B
					row = sheet.getRow(14);
					Cell R15cell1 = row.createCell(1);
					if (record.getR15_ex_rate_buy() != null) {
						R15cell1.setCellValue(record.getR15_ex_rate_buy().doubleValue());
						R15cell1.setCellStyle(rateStyle);
					} else {
						R15cell1.setCellValue("");
						R15cell1.setCellStyle(textStyle);
					}

// R15 Col C
					Cell R15cell2 = row.createCell(2);
					if (record.getR15_ex_rate_mid() != null) {
						R15cell2.setCellValue(record.getR15_ex_rate_mid().doubleValue());
						R15cell2.setCellStyle(rateStyle);
					} else {
						R15cell2.setCellValue("");
						R15cell2.setCellStyle(textStyle);
					}

// R15 Col D
					Cell R15cell3 = row.createCell(3);
					if (record.getR15_ex_rate_sell() != null) {
						R15cell3.setCellValue(record.getR15_ex_rate_sell().doubleValue());
						R15cell3.setCellStyle(rateStyle);
					} else {
						R15cell3.setCellValue("");
						R15cell3.setCellStyle(textStyle);
					}

// R15 Col E
					Cell R15cell4 = row.createCell(4);
					if (record.getR15_current() != null) {
						R15cell4.setCellValue(record.getR15_current().doubleValue());
						R15cell4.setCellStyle(numberStyle);
					} else {
						R15cell4.setCellValue("");
						R15cell1.setCellStyle(textStyle);
					}

// R15 Col F
					Cell R15cell5 = row.createCell(5);
					if (record.getR15_call() != null) {
						R15cell5.setCellValue(record.getR15_call().doubleValue());
						R15cell5.setCellStyle(numberStyle);
					} else {
						R15cell5.setCellValue("");
						R15cell5.setCellStyle(textStyle);
					}

// R15 Col G
					Cell R15cell6 = row.createCell(6);
					if (record.getR15_savings() != null) {
						R15cell6.setCellValue(record.getR15_savings().doubleValue());
						R15cell6.setCellStyle(numberStyle);
					} else {
						R15cell6.setCellValue("");
						R15cell6.setCellStyle(textStyle);

					}

// R15 Col H
					Cell R15cell7 = row.createCell(7);
					if (record.getR15_notice_0to31() != null) {
						R15cell7.setCellValue(record.getR15_notice_0to31().doubleValue());
						R15cell7.setCellStyle(numberStyle);
					} else {
						R15cell7.setCellValue("");
						R15cell7.setCellStyle(textStyle);

					}

// R15 Col I
					Cell R15cell8 = row.createCell(8);
					if (record.getR15_notice_32to88() != null) {
						R15cell8.setCellValue(record.getR15_notice_32to88().doubleValue());
						R15cell8.setCellStyle(numberStyle);
					} else {
						R15cell8.setCellValue("");
						R15cell8.setCellStyle(textStyle);
					}

// R15 Col J
					Cell R15cell9 = row.createCell(9);
					if (record.getR15_fix_depo_91_day_depo() != null) {
						R15cell9.setCellValue(record.getR15_fix_depo_91_day_depo().doubleValue());
						R15cell9.setCellStyle(numberStyle);
					} else {
						R15cell9.setCellValue("");
						R15cell9.setCellStyle(textStyle);
					}

// R15 Col K
					Cell R15cell10 = row.createCell(10);
					if (record.getR15_fix_depo_1to2() != null) {
						R15cell10.setCellValue(record.getR15_fix_depo_1to2().doubleValue());
						R15cell10.setCellStyle(numberStyle);
					} else {
						R15cell10.setCellValue("");
						R15cell10.setCellStyle(textStyle);
					}

// R15 Col L
					Cell R15cell11 = row.createCell(11);
					if (record.getR15_fix_depo_4to6() != null) {
						R15cell11.setCellValue(record.getR15_fix_depo_4to6().doubleValue());
						R15cell11.setCellStyle(numberStyle);
					} else {
						R15cell11.setCellValue("");
						R15cell11.setCellStyle(textStyle);
					}

// R15 Col M
					Cell R15cell12 = row.createCell(12);
					if (record.getR15_fix_depo_7to12() != null) {
						R15cell12.setCellValue(record.getR15_fix_depo_7to12().doubleValue());
						R15cell12.setCellStyle(numberStyle);
					} else {
						R15cell12.setCellValue("");
						R15cell12.setCellStyle(textStyle);
					}

// R15 Col N
					Cell R15cell13 = row.createCell(13);
					if (record.getR15_fix_depo_13to18() != null) {
						R15cell13.setCellValue(record.getR15_fix_depo_13to18().doubleValue());
						R15cell13.setCellStyle(numberStyle);
					} else {
						R15cell13.setCellValue("");
						R15cell13.setCellStyle(textStyle);
					}

// R15 Col O
					Cell R15cell14 = row.createCell(14);
					if (record.getR15_fix_depo_19to24() != null) {
						R15cell14.setCellValue(record.getR15_fix_depo_19to24().doubleValue());
						R15cell14.setCellStyle(numberStyle);
					} else {
						R15cell14.setCellValue("");
						R15cell14.setCellStyle(textStyle);
					}

// R15 Col P
					Cell R15cell15 = row.createCell(15);
					if (record.getR15_fix_depo_over24() != null) {
						R15cell15.setCellValue(record.getR15_fix_depo_over24().doubleValue());
						R15cell15.setCellStyle(numberStyle);
					} else {
						R15cell15.setCellValue("");
						R15cell15.setCellStyle(textStyle);
					}

// R15 Col Q
					Cell R15cell16 = row.createCell(16);
					if (record.getR15_cer_of_depo() != null) {
						R15cell16.setCellValue(record.getR15_cer_of_depo().doubleValue());
						R15cell16.setCellStyle(numberStyle);
					} else {
						R15cell16.setCellValue("");
						R15cell16.setCellStyle(textStyle);
					}

// R15 Col S
					Cell R15cell18 = row.createCell(18);
					if (record.getR15_pula_equivalent() != null) {
						R15cell18.setCellValue(record.getR15_pula_equivalent().doubleValue());
						R15cell18.setCellStyle(numberStyle);
					} else {
						R15cell18.setCellValue("");
						R15cell18.setCellStyle(textStyle);
					}

// R15 Col T
//					Cell R15cell19 = row.createCell(19);
//					if (record.getR15_avg_pula_equivalent() != null) {
//						R15cell19.setCellValue(record.getR15_avg_pula_equivalent().doubleValue());
//						R15cell19.setCellStyle(numberStyle);
//					} else {
//						R15cell19.setCellValue("");
//						R15cell19.setCellStyle(textStyle);
//					}

// R16 Col B
					row = sheet.getRow(15);
					Cell R16cell1 = row.createCell(1);
					if (record.getR16_ex_rate_buy() != null) {
						R16cell1.setCellValue(record.getR16_ex_rate_buy().doubleValue());
						R16cell1.setCellStyle(rateStyle);
					} else {
						R16cell1.setCellValue("");
						R16cell1.setCellStyle(textStyle);
					}

// R16 Col C
					Cell R16cell2 = row.createCell(2);
					if (record.getR16_ex_rate_mid() != null) {
						R16cell2.setCellValue(record.getR16_ex_rate_mid().doubleValue());
						R16cell2.setCellStyle(rateStyle);
					} else {
						R16cell2.setCellValue("");
						R16cell2.setCellStyle(textStyle);
					}

// R16 Col D
					Cell R16cell3 = row.createCell(3);
					if (record.getR16_ex_rate_sell() != null) {
						R16cell3.setCellValue(record.getR16_ex_rate_sell().doubleValue());
						R16cell3.setCellStyle(rateStyle);
					} else {
						R16cell3.setCellValue("");
						R16cell3.setCellStyle(textStyle);
					}

// R16 Col E
					Cell R16cell4 = row.createCell(4);
					if (record.getR16_current() != null) {
						R16cell4.setCellValue(record.getR16_current().doubleValue());
						R16cell4.setCellStyle(numberStyle);
					} else {
						R16cell4.setCellValue("");
						R16cell1.setCellStyle(textStyle);
					}

// R16 Col F
					Cell R16cell5 = row.createCell(5);
					if (record.getR16_call() != null) {
						R16cell5.setCellValue(record.getR16_call().doubleValue());
						R16cell5.setCellStyle(numberStyle);
					} else {
						R16cell5.setCellValue("");
						R16cell5.setCellStyle(textStyle);
					}

// R16 Col G
					Cell R16cell6 = row.createCell(6);
					if (record.getR16_savings() != null) {
						R16cell6.setCellValue(record.getR16_savings().doubleValue());
						R16cell6.setCellStyle(numberStyle);
					} else {
						R16cell6.setCellValue("");
						R16cell6.setCellStyle(textStyle);

					}

// R16 Col H
					Cell R16cell7 = row.createCell(7);
					if (record.getR16_notice_0to31() != null) {
						R16cell7.setCellValue(record.getR16_notice_0to31().doubleValue());
						R16cell7.setCellStyle(numberStyle);
					} else {
						R16cell7.setCellValue("");
						R16cell7.setCellStyle(textStyle);

					}

// R16 Col I
					Cell R16cell8 = row.createCell(8);
					if (record.getR16_notice_32to88() != null) {
						R16cell8.setCellValue(record.getR16_notice_32to88().doubleValue());
						R16cell8.setCellStyle(numberStyle);
					} else {
						R16cell8.setCellValue("");
						R16cell8.setCellStyle(textStyle);
					}

// R16 Col J
					Cell R16cell9 = row.createCell(9);
					if (record.getR16_fix_depo_91_day_depo() != null) {
						R16cell9.setCellValue(record.getR16_fix_depo_91_day_depo().doubleValue());
						R16cell9.setCellStyle(numberStyle);
					} else {
						R16cell9.setCellValue("");
						R16cell9.setCellStyle(textStyle);
					}

// R16 Col K
					Cell R16cell10 = row.createCell(10);
					if (record.getR16_fix_depo_1to2() != null) {
						R16cell10.setCellValue(record.getR16_fix_depo_1to2().doubleValue());
						R16cell10.setCellStyle(numberStyle);
					} else {
						R16cell10.setCellValue("");
						R16cell10.setCellStyle(textStyle);
					}

// R16 Col L
					Cell R16cell11 = row.createCell(11);
					if (record.getR16_fix_depo_4to6() != null) {
						R16cell11.setCellValue(record.getR16_fix_depo_4to6().doubleValue());
						R16cell11.setCellStyle(numberStyle);
					} else {
						R16cell11.setCellValue("");
						R16cell11.setCellStyle(textStyle);
					}

// R16 Col M
					Cell R16cell12 = row.createCell(12);
					if (record.getR16_fix_depo_7to12() != null) {
						R16cell12.setCellValue(record.getR16_fix_depo_7to12().doubleValue());
						R16cell12.setCellStyle(numberStyle);
					} else {
						R16cell12.setCellValue("");
						R16cell12.setCellStyle(textStyle);
					}

// R16 Col N
					Cell R16cell13 = row.createCell(13);
					if (record.getR16_fix_depo_13to18() != null) {
						R16cell13.setCellValue(record.getR16_fix_depo_13to18().doubleValue());
						R16cell13.setCellStyle(numberStyle);
					} else {
						R16cell13.setCellValue("");
						R16cell13.setCellStyle(textStyle);
					}

// R16 Col O
					Cell R16cell14 = row.createCell(14);
					if (record.getR16_fix_depo_19to24() != null) {
						R16cell14.setCellValue(record.getR16_fix_depo_19to24().doubleValue());
						R16cell14.setCellStyle(numberStyle);
					} else {
						R16cell14.setCellValue("");
						R16cell14.setCellStyle(textStyle);
					}

// R16 Col P
					Cell R16cell15 = row.createCell(15);
					if (record.getR16_fix_depo_over24() != null) {
						R16cell15.setCellValue(record.getR16_fix_depo_over24().doubleValue());
						R16cell15.setCellStyle(numberStyle);
					} else {
						R16cell15.setCellValue("");
						R16cell15.setCellStyle(textStyle);

					}

// R16 Col Q
					Cell R16cell16 = row.createCell(16);
					if (record.getR16_cer_of_depo() != null) {
						R16cell16.setCellValue(record.getR16_cer_of_depo().doubleValue());
						R16cell16.setCellStyle(numberStyle);
					} else {
						R16cell16.setCellValue("");
						R16cell16.setCellStyle(textStyle);
					}

// R16 Col S
					Cell R16cell18 = row.createCell(18);
					if (record.getR16_pula_equivalent() != null) {
						R16cell18.setCellValue(record.getR16_pula_equivalent().doubleValue());
						R16cell18.setCellStyle(numberStyle);
					} else {
						R16cell18.setCellValue("");
						R16cell18.setCellStyle(textStyle);
					}

// R16 Col T
//					Cell R16cell19 = row.createCell(19);
//					if (record.getR16_avg_pula_equivalent() != null) {
//						R16cell19.setCellValue(record.getR16_avg_pula_equivalent().doubleValue());
//						R16cell19.setCellStyle(numberStyle);
//					} else {
//						R16cell19.setCellValue("");
//						R16cell19.setCellStyle(textStyle);
//					}

// R17 Col B
					row = sheet.getRow(16);
					Cell R17cell1 = row.createCell(1);
					if (record.getR17_ex_rate_buy() != null) {
						R17cell1.setCellValue(record.getR17_ex_rate_buy().doubleValue());
						R17cell1.setCellStyle(numberStyle);
					} else {
						R17cell1.setCellValue("");
						R17cell1.setCellStyle(textStyle);
					}

// R17 Col C
					Cell R17cell2 = row.createCell(2);
					if (record.getR17_ex_rate_mid() != null) {
						R17cell2.setCellValue(record.getR17_ex_rate_mid().doubleValue());
						R17cell2.setCellStyle(numberStyle);
					} else {
						R17cell2.setCellValue("");
						R17cell2.setCellStyle(textStyle);
					}

// R17 Col D
					Cell R17cell3 = row.createCell(3);
					if (record.getR17_ex_rate_sell() != null) {
						R17cell3.setCellValue(record.getR17_ex_rate_sell().doubleValue());
						R17cell3.setCellStyle(numberStyle);
					} else {
						R17cell3.setCellValue("");
						R17cell3.setCellStyle(textStyle);
					}

// R18 Col B
					row = sheet.getRow(17);
					Cell R18cell1 = row.createCell(1);
					if (record.getR18_ex_rate_buy() != null) {
						R18cell1.setCellValue(record.getR18_ex_rate_buy().doubleValue());
						R18cell1.setCellStyle(numberStyle);
					} else {
						R18cell1.setCellValue("");
						R18cell1.setCellStyle(textStyle);
					}

// R18 Col C
					Cell R18cell2 = row.createCell(2);
					if (record.getR18_ex_rate_mid() != null) {
						R18cell2.setCellValue(record.getR18_ex_rate_mid().doubleValue());
						R18cell2.setCellStyle(numberStyle);
					} else {
						R18cell2.setCellValue("");
						R18cell2.setCellStyle(textStyle);
					}

// R18 Col D
					Cell R18cell3 = row.createCell(3);
					if (record.getR18_ex_rate_sell() != null) {
						R18cell3.setCellValue(record.getR18_ex_rate_sell().doubleValue());
						R18cell3.setCellStyle(numberStyle);
					} else {
						R18cell3.setCellValue("");
						R18cell3.setCellStyle(textStyle);
					}

// R18 Col E
					Cell R18cell4 = row.createCell(4);
					if (record.getR18_current() != null) {
						R18cell4.setCellValue(record.getR18_current().doubleValue());
						R18cell4.setCellStyle(numberStyle);
					} else {
						R18cell4.setCellValue("");
						R18cell1.setCellStyle(textStyle);
					}

// R18 Col F
					Cell R18cell5 = row.createCell(5);
					if (record.getR18_call() != null) {
						R18cell5.setCellValue(record.getR18_call().doubleValue());
						R18cell5.setCellStyle(numberStyle);
					} else {
						R18cell5.setCellValue("");
						R18cell5.setCellStyle(textStyle);
					}

// R18 Col G
					Cell R18cell6 = row.createCell(6);
					if (record.getR18_savings() != null) {
						R18cell6.setCellValue(record.getR18_savings().doubleValue());
						R18cell6.setCellStyle(numberStyle);
					} else {
						R18cell6.setCellValue("");
						R18cell6.setCellStyle(textStyle);

					}

// R18 Col H
					Cell R18cell7 = row.createCell(7);
					if (record.getR18_notice_0to31() != null) {
						R18cell7.setCellValue(record.getR18_notice_0to31().doubleValue());
						R18cell7.setCellStyle(numberStyle);
					} else {
						R18cell7.setCellValue("");
						R18cell7.setCellStyle(textStyle);

					}

// R18 Col I
					Cell R18cell8 = row.createCell(8);
					if (record.getR18_notice_32to88() != null) {
						R18cell8.setCellValue(record.getR18_notice_32to88().doubleValue());
						R18cell8.setCellStyle(numberStyle);
					} else {
						R18cell8.setCellValue("");
						R18cell8.setCellStyle(textStyle);
					}

// R18 Col J
					Cell R18cell9 = row.createCell(9);
					if (record.getR18_fix_depo_91_day_depo() != null) {
						R18cell9.setCellValue(record.getR18_fix_depo_91_day_depo().doubleValue());
						R18cell9.setCellStyle(numberStyle);
					} else {
						R18cell9.setCellValue("");
						R18cell9.setCellStyle(textStyle);
					}

// R18 Col K
					Cell R18cell10 = row.createCell(10);
					if (record.getR18_fix_depo_1to2() != null) {
						R18cell10.setCellValue(record.getR18_fix_depo_1to2().doubleValue());
						R18cell10.setCellStyle(numberStyle);
					} else {
						R18cell10.setCellValue("");
						R18cell10.setCellStyle(textStyle);
					}

// R18 Col L
					Cell R18cell11 = row.createCell(11);
					if (record.getR18_fix_depo_4to6() != null) {
						R18cell11.setCellValue(record.getR18_fix_depo_4to6().doubleValue());
						R18cell11.setCellStyle(numberStyle);
					} else {
						R18cell11.setCellValue("");
						R18cell11.setCellStyle(textStyle);
					}

// R18 Col M
					Cell R18cell12 = row.createCell(12);
					if (record.getR18_fix_depo_7to12() != null) {
						R18cell12.setCellValue(record.getR18_fix_depo_7to12().doubleValue());
						R18cell12.setCellStyle(numberStyle);
					} else {
						R18cell12.setCellValue("");
						R18cell12.setCellStyle(textStyle);
					}

// R18 Col N
					Cell R18cell13 = row.createCell(13);
					if (record.getR18_fix_depo_13to18() != null) {
						R18cell13.setCellValue(record.getR18_fix_depo_13to18().doubleValue());
						R18cell13.setCellStyle(numberStyle);
					} else {
						R18cell13.setCellValue("");
						R18cell13.setCellStyle(textStyle);
					}

// R18 Col O
					Cell R18cell14 = row.createCell(14);
					if (record.getR18_fix_depo_19to24() != null) {
						R18cell14.setCellValue(record.getR18_fix_depo_19to24().doubleValue());
						R18cell14.setCellStyle(numberStyle);
					} else {
						R18cell14.setCellValue("");
						R18cell14.setCellStyle(textStyle);
					}

// R18 Col P
					Cell R18cell15 = row.createCell(15);
					if (record.getR18_fix_depo_over24() != null) {
						R18cell15.setCellValue(record.getR18_fix_depo_over24().doubleValue());
						R18cell15.setCellStyle(numberStyle);
					} else {
						R18cell15.setCellValue("");
						R18cell15.setCellStyle(textStyle);
					}

// R18 Col Q
					Cell R18cell16 = row.createCell(16);
					if (record.getR18_cer_of_depo() != null) {
						R18cell16.setCellValue(record.getR18_cer_of_depo().doubleValue());
						R18cell16.setCellStyle(numberStyle);
					} else {
						R18cell16.setCellValue("");
						R18cell16.setCellStyle(textStyle);
					}
// R18 Col R
					Cell R18cell17 = row.createCell(17);
					if (record.getR18_total() != null) {
						R18cell17.setCellValue(record.getR18_total().doubleValue());
						R18cell17.setCellStyle(numberStyle);
					} else {
						R18cell17.setCellValue("");
						R18cell17.setCellStyle(textStyle);
					}
// R18 Col S
					Cell R18cell18 = row.createCell(18);
					if (record.getR18_pula_equivalent() != null) {
						R18cell18.setCellValue(record.getR18_pula_equivalent().doubleValue());
						R18cell18.setCellStyle(numberStyle);
					} else {
						R18cell18.setCellValue("");
						R18cell18.setCellStyle(textStyle);
					}
// R18 Col S
//					Cell R18cell19 = row.createCell(19);
//					if (record.getR18_avg_pula_equivalent() != null) {
//						R18cell19.setCellValue(record.getR18_avg_pula_equivalent().doubleValue());
//						R18cell18.setCellStyle(numberStyle);
//					} else {
//						R18cell19.setCellValue("");
//						R18cell19.setCellStyle(textStyle);
//					}

//Entity 2
// R28 Col B
					row = sheet.getRow(27);
					Cell R28cell1 = row.createCell(1);
					if (record.getR28_import() != null) {
						R28cell1.setCellValue(record.getR28_import().doubleValue());
						R28cell1.setCellStyle(numberStyle);
					} else {
						R28cell1.setCellValue("");
						R28cell1.setCellStyle(textStyle);
					}
// R28 Col C
					Cell R28cell2 = row.createCell(2);
					if (record.getR28_investment() != null) {
						R28cell2.setCellValue(record.getR28_investment().doubleValue());
						R28cell2.setCellStyle(numberStyle);
					} else {
						R28cell2.setCellValue("");
						R28cell2.setCellStyle(textStyle);
					}
// R28 Col D
					Cell R28cell3 = row.createCell(3);
					if (record.getR28_other() != null) {
						R28cell3.setCellValue(record.getR28_other().doubleValue());
						R28cell3.setCellStyle(numberStyle);
					} else {
						R28cell3.setCellValue("");
						R28cell3.setCellStyle(textStyle);
					}
// R29 Col B
					row = sheet.getRow(28);
					Cell R29cell1 = row.createCell(1);
					if (record.getR29_import() != null) {
						R29cell1.setCellValue(record.getR29_import().doubleValue());
						R29cell1.setCellStyle(numberStyle);
					} else {
						R29cell1.setCellValue("");
						R29cell1.setCellStyle(textStyle);
					}
// R29 Col C
					Cell R29cell2 = row.createCell(2);
					if (record.getR29_investment() != null) {
						R29cell2.setCellValue(record.getR29_investment().doubleValue());
						R29cell2.setCellStyle(numberStyle);
					} else {
						R29cell2.setCellValue("");
						R29cell2.setCellStyle(textStyle);
					}
// R29 Col D
					Cell R29cell3 = row.createCell(3);
					if (record.getR29_other() != null) {
						R29cell3.setCellValue(record.getR29_other().doubleValue());
						R29cell3.setCellStyle(numberStyle);
					} else {
						R29cell3.setCellValue("");
						R29cell3.setCellStyle(textStyle);
					}

// R30 Col B
					row = sheet.getRow(29);
					Cell R30cell1 = row.createCell(1);
					if (record.getR30_import() != null) {
						R30cell1.setCellValue(record.getR30_import().doubleValue());
						R30cell1.setCellStyle(numberStyle);
					} else {
						R30cell1.setCellValue("");
						R30cell1.setCellStyle(textStyle);
					}
// R30 Col C
					Cell R30cell2 = row.createCell(2);
					if (record.getR30_investment() != null) {
						R30cell2.setCellValue(record.getR30_investment().doubleValue());
						R30cell2.setCellStyle(numberStyle);
					} else {
						R30cell2.setCellValue("");
						R30cell2.setCellStyle(textStyle);
					}
// R30 Col D
					Cell R30cell3 = row.createCell(3);
					if (record.getR30_other() != null) {
						R30cell3.setCellValue(record.getR30_other().doubleValue());
						R30cell3.setCellStyle(numberStyle);
					} else {
						R30cell3.setCellValue("");
						R30cell3.setCellStyle(textStyle);
					}
// R31 Col B
					row = sheet.getRow(30);
					Cell R31cell1 = row.createCell(1);
					if (record.getR31_import() != null) {
						R31cell1.setCellValue(record.getR31_import().doubleValue());
						R31cell1.setCellStyle(numberStyle);
					} else {
						R31cell1.setCellValue("");
						R31cell1.setCellStyle(textStyle);
					}
// R31 Col C
					Cell R31cell2 = row.createCell(2);
					if (record.getR31_investment() != null) {
						R31cell2.setCellValue(record.getR31_investment().doubleValue());
						R31cell2.setCellStyle(numberStyle);
					} else {
						R31cell2.setCellValue("");
						R31cell2.setCellStyle(textStyle);
					}
// R31 Col D
					Cell R31cell3 = row.createCell(3);
					if (record.getR31_other() != null) {
						R31cell3.setCellValue(record.getR31_other().doubleValue());
						R31cell3.setCellStyle(numberStyle);
					} else {
						R31cell3.setCellValue("");
						R31cell3.setCellStyle(textStyle);
					}
// R32 Col B
					row = sheet.getRow(31);
					Cell R32cell1 = row.createCell(1);
					if (record.getR32_import() != null) {
						R32cell1.setCellValue(record.getR32_import().doubleValue());
						R32cell1.setCellStyle(numberStyle);
					} else {
						R32cell1.setCellValue("");
						R32cell1.setCellStyle(textStyle);
					}
// R32 Col C
					Cell R32cell2 = row.createCell(2);
					if (record.getR32_investment() != null) {
						R32cell2.setCellValue(record.getR32_investment().doubleValue());
						R32cell2.setCellStyle(numberStyle);
					} else {
						R32cell2.setCellValue("");
						R32cell2.setCellStyle(textStyle);
					}
// R32 Col D
					Cell R32cell3 = row.createCell(3);
					if (record.getR32_other() != null) {
						R32cell3.setCellValue(record.getR32_other().doubleValue());
						R32cell3.setCellStyle(numberStyle);
					} else {
						R32cell3.setCellValue("");
						R32cell3.setCellStyle(textStyle);
					}
// R33 Col B
					row = sheet.getRow(32);
					Cell R33cell1 = row.createCell(1);
					if (record.getR33_import() != null) {
						R33cell1.setCellValue(record.getR33_import().doubleValue());
						R33cell1.setCellStyle(numberStyle);
					} else {
						R33cell1.setCellValue("");
						R33cell1.setCellStyle(textStyle);
					}
// R33 Col C
					Cell R33cell2 = row.createCell(2);
					if (record.getR33_investment() != null) {
						R33cell2.setCellValue(record.getR33_investment().doubleValue());
						R33cell2.setCellStyle(numberStyle);
					} else {
						R33cell2.setCellValue("");
						R33cell2.setCellStyle(textStyle);
					}
// R33 Col D
					Cell R33cell3 = row.createCell(3);
					if (record.getR33_other() != null) {
						R33cell3.setCellValue(record.getR33_other().doubleValue());
						R33cell3.setCellStyle(numberStyle);
					} else {
						R33cell3.setCellValue("");
						R33cell3.setCellStyle(textStyle);
					}

//Entity 3

					row = sheet.getRow(27);
					Cell R28cell1e3 = row.createCell(8);
					if (record.getR28_residents() != null) {
						R28cell1e3.setCellValue(record.getR28_residents().doubleValue());
						R28cell1e3.setCellStyle(numberStyle);
					} else {
						R28cell1e3.setCellValue("");
						R28cell1e3.setCellStyle(textStyle);
					}
// R28 Col C
					Cell R28cell2e3 = row.createCell(9);
					if (record.getR28_non_residents() != null) {
						R28cell2e3.setCellValue(record.getR28_non_residents().doubleValue());
						R28cell2e3.setCellStyle(numberStyle);
					} else {
						R28cell2e3.setCellValue("");
						R28cell2e3.setCellStyle(textStyle);
					}
// R29 Col B
					row = sheet.getRow(28);
					Cell R29cell1e3 = row.createCell(8);
					if (record.getR29_residents() != null) {
						R29cell1e3.setCellValue(record.getR29_residents().doubleValue());
						R29cell1e3.setCellStyle(numberStyle);
					} else {
						R29cell1e3.setCellValue("");
						R29cell1e3.setCellStyle(textStyle);
					}
// R29 Col C
					Cell R29cell2e3 = row.createCell(9);
					if (record.getR29_non_residents() != null) {
						R29cell2e3.setCellValue(record.getR29_non_residents().doubleValue());
						R29cell2e3.setCellStyle(numberStyle);
					} else {
						R29cell2e3.setCellValue("");
						R29cell2e3.setCellStyle(textStyle);
					}
// R30 Col B
					row = sheet.getRow(29);
					Cell R30cell1e3 = row.createCell(8);
					if (record.getR30_residents() != null) {
						R30cell1e3.setCellValue(record.getR30_residents().doubleValue());
						R30cell1e3.setCellStyle(numberStyle);
					} else {
						R30cell1e3.setCellValue("");
						R30cell1e3.setCellStyle(textStyle);
					}
// R30 Col C
					Cell R30cell2e3 = row.createCell(9);
					if (record.getR30_non_residents() != null) {
						R30cell2e3.setCellValue(record.getR30_non_residents().doubleValue());
						R30cell2e3.setCellStyle(numberStyle);
					} else {
						R30cell2e3.setCellValue("");
						R30cell2e3.setCellStyle(textStyle);
					}
// R31 Col B
					row = sheet.getRow(30);
					Cell R31cell1e3 = row.createCell(8);
					if (record.getR31_residents() != null) {
						R31cell1e3.setCellValue(record.getR31_residents().doubleValue());
						R31cell1e3.setCellStyle(numberStyle);
					} else {
						R31cell1e3.setCellValue("");
						R31cell1e3.setCellStyle(textStyle);
					}
// R31 Col C
					Cell R31cell2e3 = row.createCell(9);
					if (record.getR31_non_residents() != null) {
						R31cell2e3.setCellValue(record.getR31_non_residents().doubleValue());
						R31cell2e3.setCellStyle(numberStyle);
					} else {
						R31cell2e3.setCellValue("");
						R31cell2e3.setCellStyle(textStyle);
					}

// R32 Col B
					row = sheet.getRow(31);
					Cell R32cell1e3 = row.createCell(8);
					if (record.getR32_residents() != null) {
						R32cell1e3.setCellValue(record.getR32_residents().doubleValue());
						R32cell1e3.setCellStyle(numberStyle);
					} else {
						R32cell1e3.setCellValue("");
						R32cell1e3.setCellStyle(textStyle);
					}
// R32 Col C
					Cell R32cell2e3 = row.createCell(9);
					if (record.getR32_non_residents() != null) {
						R32cell2e3.setCellValue(record.getR32_non_residents().doubleValue());
						R32cell2e3.setCellStyle(numberStyle);
					} else {
						R32cell2e3.setCellValue("");
						R32cell2e3.setCellStyle(textStyle);
					}
// R33 Col B
					row = sheet.getRow(32);
					Cell R33cell1e3 = row.createCell(8);
					if (record.getR33_residents() != null) {
						R33cell1e3.setCellValue(record.getR33_residents().doubleValue());
						R33cell1e3.setCellStyle(numberStyle);
					} else {
						R33cell1e3.setCellValue("");
						R33cell1e3.setCellStyle(textStyle);
					}
// R33 Col C
					Cell R33cell2e3 = row.createCell(9);
					if (record.getR33_non_residents() != null) {
						R33cell2e3.setCellValue(record.getR33_non_residents().doubleValue());
						R33cell2e3.setCellStyle(numberStyle);
					} else {
						R33cell2e3.setCellValue("");
						R33cell2e3.setCellStyle(textStyle);
					}

				}

				workbook.setForceFormulaRecalculation(true);
			} else {

			}

// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());
			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_DEP3 ARCHIVAL SUMMARY", null,
						"M_DEP3_ARCHIVALTABLE_SUMMARY");
			}
			return out.toByteArray();
		}

	}

	// Archival Email Excel
	// ------------------------------
	// GENERATE EMAIL ARCHIVAL EXCEL
	// ------------------------------
	public byte[] BRRS_M_DEP3EmailArchivalExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Archival Email Excel generation process in memory.");

		List<M_DEP3_Archival_Summary_Entity> dataList = jdbcTemplate.query(
				"select * from BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY where REPORT_DATE = ? and REPORT_VERSION = ?",
				new Object[] { dateformat.parse(todate), version }, new M_DEP3_Archival_Summary_EntityRowMapper());

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for BRRS_M_DEP3 report. Returning empty result.");
			return new byte[0];
		}

		String templateDir = env.getProperty("output.exportpathtemp");
		String templateFileName = filename;
		System.out.println(filename);
		Path templatePath = Paths.get(templateDir, templateFileName);
		System.out.println(templatePath);

		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());

		if (!Files.exists(templatePath)) {
			// This specific exception will be caught by the controller.
			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
		}
		if (!Files.isReadable(templatePath)) {
			// A specific exception for permission errors.
			throw new SecurityException(
					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
		}

		// This try-with-resources block is perfect. It guarantees all resources are
		// closed automatically.
		try (InputStream templateInputStream = Files.newInputStream(templatePath);
				Workbook workbook = WorkbookFactory.create(templateInputStream);
				ByteArrayOutputStream out = new ByteArrayOutputStream()) {

			Sheet sheet = workbook.getSheetAt(0);

			// --- Style Definitions ---
			CreationHelper createHelper = workbook.getCreationHelper();

			CellStyle dateStyle = workbook.createCellStyle();
			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
			dateStyle.setBorderBottom(BorderStyle.THIN);
			dateStyle.setBorderTop(BorderStyle.THIN);
			dateStyle.setBorderLeft(BorderStyle.THIN);
			dateStyle.setBorderRight(BorderStyle.THIN);

			CellStyle textStyle = workbook.createCellStyle();
			textStyle.setBorderBottom(BorderStyle.THIN);
			textStyle.setBorderTop(BorderStyle.THIN);
			textStyle.setBorderLeft(BorderStyle.THIN);
			textStyle.setBorderRight(BorderStyle.THIN);

			// Create the font
			Font font = workbook.createFont();
			font.setFontHeightInPoints((short) 8); // size 8
			font.setFontName("Arial");

			CellStyle numberStyle = workbook.createCellStyle();
			// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
			numberStyle.setBorderBottom(BorderStyle.THIN);
			numberStyle.setBorderTop(BorderStyle.THIN);
			numberStyle.setBorderLeft(BorderStyle.THIN);
			numberStyle.setBorderRight(BorderStyle.THIN);
			numberStyle.setFont(font);
			// Exchange rates (Buy / Mid / Sell) are shown to 4 decimals
			CellStyle rateStyle = workbook.createCellStyle();
			rateStyle.cloneStyleFrom(numberStyle);
			rateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("0.0000"));
			// --- End of Style Definitions ---

			int startRow = 6;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {
					M_DEP3_Archival_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}
//EMAIL
					Cell R12Cell = row.createCell(2);

					if (record.getReportDate() != null) {

						R12Cell.setCellValue(record.getReportDate());

						R12Cell.setCellStyle(dateStyle);

					} else {

						R12Cell.setCellValue("");

						R12Cell.setCellStyle(textStyle);
					}
					row = sheet.getRow(10);
					// R11 Col B

					Cell R11cell1 = row.createCell(1);
					if (record.getR11_ex_rate_buy() != null) {
						R11cell1.setCellValue(record.getR11_ex_rate_buy().doubleValue());
						R11cell1.setCellStyle(rateStyle);
					} else {
						R11cell1.setCellValue("");
						R11cell1.setCellStyle(textStyle);
					}

// R11 Col C
					Cell R11cell2 = row.createCell(2);
					if (record.getR11_ex_rate_mid() != null) {
						R11cell2.setCellValue(record.getR11_ex_rate_mid().doubleValue());
						R11cell2.setCellStyle(rateStyle);
					} else {
						R11cell2.setCellValue("");
						R11cell2.setCellStyle(textStyle);
					}

// R11 Col D
					Cell R11cell3 = row.createCell(3);
					if (record.getR11_ex_rate_sell() != null) {
						R11cell3.setCellValue(record.getR11_ex_rate_sell().doubleValue());
						R11cell3.setCellStyle(rateStyle);
					} else {
						R11cell3.setCellValue("");
						R11cell3.setCellStyle(textStyle);
					}

// R11 Col E
					Cell R11cell4 = row.createCell(4);
					if (record.getR11_current() != null) {
						R11cell4.setCellValue(record.getR11_current().doubleValue());
						R11cell4.setCellStyle(numberStyle);
					} else {
						R11cell4.setCellValue("");
						R11cell1.setCellStyle(textStyle);
					}

// R11 Col F
					Cell R11cell5 = row.createCell(5);
					if (record.getR11_call() != null) {
						R11cell5.setCellValue(record.getR11_call().doubleValue());
						R11cell5.setCellStyle(numberStyle);
					} else {
						R11cell5.setCellValue("");
						R11cell5.setCellStyle(textStyle);
					}

// R11 Col G
					Cell R11cell6 = row.createCell(6);
					if (record.getR11_savings() != null) {
						R11cell6.setCellValue(record.getR11_savings().doubleValue());
						R11cell6.setCellStyle(numberStyle);
					} else {
						R11cell6.setCellValue("");
						R11cell6.setCellStyle(textStyle);

					}

// R11 Col H
					Cell R11cell7 = row.createCell(7);
					if (record.getR11_notice_0to31() != null) {
						R11cell7.setCellValue(record.getR11_notice_0to31().doubleValue());
						R11cell7.setCellStyle(numberStyle);
					} else {
						R11cell7.setCellValue("");
						R11cell7.setCellStyle(textStyle);

					}

// R11 Col I
					Cell R11cell8 = row.createCell(8);
					if (record.getR11_notice_32to88() != null) {
						R11cell8.setCellValue(record.getR11_notice_32to88().doubleValue());
						R11cell8.setCellStyle(numberStyle);
					} else {
						R11cell8.setCellValue("");
						R11cell8.setCellStyle(textStyle);
					}

// R11 Col J
					Cell R11cell9 = row.createCell(9);
					if (record.getR11_fix_depo_91_day_depo() != null) {
						R11cell9.setCellValue(record.getR11_fix_depo_91_day_depo().doubleValue());
						R11cell9.setCellStyle(numberStyle);
					} else {
						R11cell9.setCellValue("");
						R11cell9.setCellStyle(textStyle);
					}

// R11 Col K
					Cell R11cell10 = row.createCell(10);
					if (record.getR11_fix_depo_1to2() != null) {
						R11cell10.setCellValue(record.getR11_fix_depo_1to2().doubleValue());
						R11cell10.setCellStyle(numberStyle);
					} else {
						R11cell10.setCellValue("");
						R11cell10.setCellStyle(textStyle);
					}

// R11 Col L
					Cell R11cell11 = row.createCell(11);
					if (record.getR11_fix_depo_4to6() != null) {
						R11cell11.setCellValue(record.getR11_fix_depo_4to6().doubleValue());
						R11cell11.setCellStyle(numberStyle);
					} else {
						R11cell11.setCellValue("");
						R11cell11.setCellStyle(textStyle);
					}

// R11 Col M
					Cell R11cell12 = row.createCell(12);
					if (record.getR11_fix_depo_7to12() != null) {
						R11cell12.setCellValue(record.getR11_fix_depo_7to12().doubleValue());
						R11cell12.setCellStyle(numberStyle);
					} else {
						R11cell12.setCellValue("");
						R11cell12.setCellStyle(textStyle);
					}

// R11 Col N
					Cell R11cell13 = row.createCell(13);
					if (record.getR11_fix_depo_13to18() != null) {
						R11cell13.setCellValue(record.getR11_fix_depo_13to18().doubleValue());
						R11cell13.setCellStyle(numberStyle);
					} else {
						R11cell13.setCellValue("");
						R11cell13.setCellStyle(textStyle);
					}

// R11 Col O
					Cell R11cell14 = row.createCell(14);
					if (record.getR11_fix_depo_19to24() != null) {
						R11cell14.setCellValue(record.getR11_fix_depo_19to24().doubleValue());
						R11cell14.setCellStyle(numberStyle);
					} else {
						R11cell14.setCellValue("");
						R11cell14.setCellStyle(textStyle);
					}

// R11 Col P
					Cell R11cell15 = row.createCell(15);
					if (record.getR11_fix_depo_over24() != null) {
						R11cell15.setCellValue(record.getR11_fix_depo_over24().doubleValue());
						R11cell15.setCellStyle(numberStyle);
					} else {
						R11cell15.setCellValue("");
						R11cell15.setCellStyle(textStyle);
					}

// R11 Col Q
					Cell R11cell16 = row.createCell(16);
					if (record.getR11_cer_of_depo() != null) {
						R11cell16.setCellValue(record.getR11_cer_of_depo().doubleValue());
						R11cell16.setCellStyle(numberStyle);
					} else {
						R11cell16.setCellValue("");
						R11cell16.setCellStyle(textStyle);

					}

// R11 Col S
					Cell R11cell18 = row.createCell(18);
					if (record.getR11_pula_equivalent() != null) {
						R11cell18.setCellValue(record.getR11_pula_equivalent().doubleValue());
						R11cell18.setCellStyle(numberStyle);
					} else {
						R11cell18.setCellValue("");
						R11cell18.setCellStyle(textStyle);
					}

// R11 Col T
					Cell R11cell19 = row.createCell(19);
					if (record.getR11_avg_pula_equivalent() != null) {
						R11cell19.setCellValue(record.getR11_avg_pula_equivalent().doubleValue());
						R11cell19.setCellStyle(numberStyle);
					} else {
						R11cell19.setCellValue("");
						R11cell19.setCellStyle(textStyle);
					}
					row = sheet.getRow(11);
// R12 Col B
					Cell R12cell1 = row.createCell(1);
					if (record.getR12_ex_rate_buy() != null) {
						R12cell1.setCellValue(record.getR12_ex_rate_buy().doubleValue());
						R12cell1.setCellStyle(rateStyle);
					} else {
						R12cell1.setCellValue("");
						R12cell1.setCellStyle(textStyle);
					}

// R12 Col C
					Cell R12cell2 = row.createCell(2);
					if (record.getR12_ex_rate_mid() != null) {
						R12cell2.setCellValue(record.getR12_ex_rate_mid().doubleValue());
						R12cell2.setCellStyle(rateStyle);
					} else {
						R12cell2.setCellValue("");
						R12cell2.setCellStyle(textStyle);
					}

// R12 Col D
					Cell R12cell3 = row.createCell(3);
					if (record.getR12_ex_rate_sell() != null) {
						R12cell3.setCellValue(record.getR12_ex_rate_sell().doubleValue());
						R12cell3.setCellStyle(rateStyle);
					} else {
						R12cell3.setCellValue("");
						R12cell3.setCellStyle(textStyle);
					}

// R12 Col E
					Cell R12cell4 = row.createCell(4);
					if (record.getR12_current() != null) {
						R12cell4.setCellValue(record.getR12_current().doubleValue());
						R12cell4.setCellStyle(numberStyle);
					} else {
						R12cell4.setCellValue("");
						R12cell1.setCellStyle(textStyle);
					}

// R12 Col F
					Cell R12cell5 = row.createCell(5);
					if (record.getR12_call() != null) {
						R12cell5.setCellValue(record.getR12_call().doubleValue());
						R12cell5.setCellStyle(numberStyle);
					} else {
						R12cell5.setCellValue("");
						R12cell5.setCellStyle(textStyle);
					}

// R12 Col G
					Cell R12cell6 = row.createCell(6);
					if (record.getR12_savings() != null) {
						R12cell6.setCellValue(record.getR12_savings().doubleValue());
						R12cell6.setCellStyle(numberStyle);
					} else {
						R12cell6.setCellValue("");
						R12cell6.setCellStyle(textStyle);

					}

// R12 Col H
					Cell R12cell7 = row.createCell(7);
					if (record.getR12_notice_0to31() != null) {
						R12cell7.setCellValue(record.getR12_notice_0to31().doubleValue());
						R12cell7.setCellStyle(numberStyle);
					} else {
						R12cell7.setCellValue("");
						R12cell7.setCellStyle(textStyle);

					}

// R12 Col I
					Cell R12cell8 = row.createCell(8);
					if (record.getR12_notice_32to88() != null) {
						R12cell8.setCellValue(record.getR12_notice_32to88().doubleValue());
						R12cell8.setCellStyle(numberStyle);
					} else {
						R12cell8.setCellValue("");
						R12cell8.setCellStyle(textStyle);
					}

// R12 Col J
					Cell R12cell9 = row.createCell(9);
					if (record.getR12_fix_depo_91_day_depo() != null) {
						R12cell9.setCellValue(record.getR12_fix_depo_91_day_depo().doubleValue());
						R12cell9.setCellStyle(numberStyle);
					} else {
						R12cell9.setCellValue("");
						R12cell9.setCellStyle(textStyle);
					}

// R12 Col K
					Cell R12cell10 = row.createCell(10);
					if (record.getR12_fix_depo_1to2() != null) {
						R12cell10.setCellValue(record.getR12_fix_depo_1to2().doubleValue());
						R12cell10.setCellStyle(numberStyle);
					} else {
						R12cell10.setCellValue("");
						R12cell10.setCellStyle(textStyle);
					}

// R12 Col L
					Cell R12cell11 = row.createCell(11);
					if (record.getR12_fix_depo_4to6() != null) {
						R12cell11.setCellValue(record.getR12_fix_depo_4to6().doubleValue());
						R12cell11.setCellStyle(numberStyle);
					} else {
						R12cell11.setCellValue("");
						R12cell11.setCellStyle(textStyle);
					}

// R12 Col M
					Cell R12cell12 = row.createCell(12);
					if (record.getR12_fix_depo_7to12() != null) {
						R12cell12.setCellValue(record.getR12_fix_depo_7to12().doubleValue());
						R12cell12.setCellStyle(numberStyle);
					} else {
						R12cell12.setCellValue("");
						R12cell12.setCellStyle(textStyle);
					}

// R12 Col N
					Cell R12cell13 = row.createCell(13);
					if (record.getR12_fix_depo_13to18() != null) {
						R12cell13.setCellValue(record.getR12_fix_depo_13to18().doubleValue());
						R12cell13.setCellStyle(numberStyle);
					} else {
						R12cell13.setCellValue("");
						R12cell13.setCellStyle(textStyle);
					}

// R12 Col O
					Cell R12cell14 = row.createCell(14);
					if (record.getR12_fix_depo_19to24() != null) {
						R12cell14.setCellValue(record.getR12_fix_depo_19to24().doubleValue());
						R12cell14.setCellStyle(numberStyle);
					} else {
						R12cell14.setCellValue("");
						R12cell14.setCellStyle(textStyle);
					}

// R12 Col P
					Cell R12cell15 = row.createCell(15);
					if (record.getR12_fix_depo_over24() != null) {
						R12cell15.setCellValue(record.getR12_fix_depo_over24().doubleValue());
						R12cell15.setCellStyle(numberStyle);
					} else {
						R12cell15.setCellValue("");
						R12cell15.setCellStyle(textStyle);
					}

// R12 Col Q
					Cell R12cell16 = row.createCell(16);
					if (record.getR12_cer_of_depo() != null) {
						R12cell16.setCellValue(record.getR12_cer_of_depo().doubleValue());
						R12cell16.setCellStyle(numberStyle);
					} else {
						R12cell16.setCellValue("");
						R12cell16.setCellStyle(textStyle);
					}

// R12 Col S
					Cell R12cell18 = row.createCell(18);
					if (record.getR12_pula_equivalent() != null) {
						R12cell18.setCellValue(record.getR12_pula_equivalent().doubleValue());
						R12cell18.setCellStyle(numberStyle);
					} else {
						R12cell18.setCellValue("");
						R12cell18.setCellStyle(textStyle);
					}

// R12 Col T
					Cell R12cell19 = row.createCell(19);
					if (record.getR12_avg_pula_equivalent() != null) {
						R12cell19.setCellValue(record.getR12_avg_pula_equivalent().doubleValue());
						R12cell19.setCellStyle(numberStyle);
					} else {
						R12cell19.setCellValue("");
						R12cell19.setCellStyle(textStyle);
					}

// R13 Col B
					row = sheet.getRow(12);
					Cell R13cell1 = row.createCell(1);
					if (record.getR13_ex_rate_buy() != null) {
						R13cell1.setCellValue(record.getR13_ex_rate_buy().doubleValue());
						R13cell1.setCellStyle(rateStyle);
					} else {
						R13cell1.setCellValue("");
						R13cell1.setCellStyle(textStyle);
					}

// R13 Col C
					Cell R13cell2 = row.createCell(2);
					if (record.getR13_ex_rate_mid() != null) {
						R13cell2.setCellValue(record.getR13_ex_rate_mid().doubleValue());
						R13cell2.setCellStyle(rateStyle);
					} else {
						R13cell2.setCellValue("");
						R13cell2.setCellStyle(textStyle);
					}

// R13 Col D
					Cell R13cell3 = row.createCell(3);
					if (record.getR13_ex_rate_sell() != null) {
						R13cell3.setCellValue(record.getR13_ex_rate_sell().doubleValue());
						R13cell3.setCellStyle(rateStyle);
					} else {
						R13cell3.setCellValue("");
						R13cell3.setCellStyle(textStyle);
					}

// R13 Col E
					Cell R13cell4 = row.createCell(4);
					if (record.getR13_current() != null) {
						R13cell4.setCellValue(record.getR13_current().doubleValue());
						R13cell4.setCellStyle(numberStyle);
					} else {
						R13cell4.setCellValue("");
						R13cell1.setCellStyle(textStyle);
					}

// R13 Col F
					Cell R13cell5 = row.createCell(5);
					if (record.getR13_call() != null) {
						R13cell5.setCellValue(record.getR13_call().doubleValue());
						R13cell5.setCellStyle(numberStyle);
					} else {
						R13cell5.setCellValue("");
						R13cell5.setCellStyle(textStyle);
					}

// R13 Col G
					Cell R13cell6 = row.createCell(6);
					if (record.getR13_savings() != null) {
						R13cell6.setCellValue(record.getR13_savings().doubleValue());
						R13cell6.setCellStyle(numberStyle);
					} else {
						R13cell6.setCellValue("");
						R13cell6.setCellStyle(textStyle);

					}

// R13 Col H
					Cell R13cell7 = row.createCell(7);
					if (record.getR13_notice_0to31() != null) {
						R13cell7.setCellValue(record.getR13_notice_0to31().doubleValue());
						R13cell7.setCellStyle(numberStyle);
					} else {
						R13cell7.setCellValue("");
						R13cell7.setCellStyle(textStyle);

					}

// R13 Col I
					Cell R13cell8 = row.createCell(8);
					if (record.getR13_notice_32to88() != null) {
						R13cell8.setCellValue(record.getR13_notice_32to88().doubleValue());
						R13cell8.setCellStyle(numberStyle);
					} else {
						R13cell8.setCellValue("");
						R13cell8.setCellStyle(textStyle);
					}

// R13 Col J
					Cell R13cell9 = row.createCell(9);
					if (record.getR13_fix_depo_91_day_depo() != null) {
						R13cell9.setCellValue(record.getR13_fix_depo_91_day_depo().doubleValue());
						R13cell9.setCellStyle(numberStyle);
					} else {
						R13cell9.setCellValue("");
						R13cell9.setCellStyle(textStyle);
					}

// R13 Col K
					Cell R13cell10 = row.createCell(10);
					if (record.getR13_fix_depo_1to2() != null) {
						R13cell10.setCellValue(record.getR13_fix_depo_1to2().doubleValue());
						R13cell10.setCellStyle(numberStyle);
					} else {
						R13cell10.setCellValue("");
						R13cell10.setCellStyle(textStyle);
					}

// R13 Col L
					Cell R13cell11 = row.createCell(11);
					if (record.getR13_fix_depo_4to6() != null) {
						R13cell11.setCellValue(record.getR13_fix_depo_4to6().doubleValue());
						R13cell11.setCellStyle(numberStyle);
					} else {
						R13cell11.setCellValue("");
						R13cell11.setCellStyle(textStyle);
					}

// R13 Col M
					Cell R13cell12 = row.createCell(12);
					if (record.getR13_fix_depo_7to12() != null) {
						R13cell12.setCellValue(record.getR13_fix_depo_7to12().doubleValue());
						R13cell12.setCellStyle(numberStyle);
					} else {
						R13cell12.setCellValue("");
						R13cell12.setCellStyle(textStyle);
					}

// R13 Col N
					Cell R13cell13 = row.createCell(13);
					if (record.getR13_fix_depo_13to18() != null) {
						R13cell13.setCellValue(record.getR13_fix_depo_13to18().doubleValue());
						R13cell13.setCellStyle(numberStyle);
					} else {
						R13cell13.setCellValue("");
						R13cell13.setCellStyle(textStyle);
					}

// R13 Col O
					Cell R13cell14 = row.createCell(14);
					if (record.getR13_fix_depo_19to24() != null) {
						R13cell14.setCellValue(record.getR13_fix_depo_19to24().doubleValue());
						R13cell14.setCellStyle(numberStyle);
					} else {
						R13cell14.setCellValue("");
						R13cell14.setCellStyle(textStyle);
					}

// R13 Col P
					Cell R13cell15 = row.createCell(15);
					if (record.getR13_fix_depo_over24() != null) {
						R13cell15.setCellValue(record.getR13_fix_depo_over24().doubleValue());
						R13cell15.setCellStyle(numberStyle);
					} else {
						R13cell15.setCellValue("");
						R13cell15.setCellStyle(textStyle);
					}

// R13 Col Q
					Cell R13cell16 = row.createCell(16);
					if (record.getR13_cer_of_depo() != null) {
						R13cell16.setCellValue(record.getR13_cer_of_depo().doubleValue());
						R13cell16.setCellStyle(numberStyle);
					} else {
						R13cell16.setCellValue("");
						R13cell16.setCellStyle(textStyle);
					}

// R13 Col S
					Cell R13cell18 = row.createCell(18);
					if (record.getR13_pula_equivalent() != null) {
						R13cell18.setCellValue(record.getR13_pula_equivalent().doubleValue());
						R13cell18.setCellStyle(numberStyle);
					} else {
						R13cell18.setCellValue("");
						R13cell18.setCellStyle(textStyle);
					}

// R13 Col T
					Cell R13cell19 = row.createCell(19);
					if (record.getR13_avg_pula_equivalent() != null) {
						R13cell19.setCellValue(record.getR13_avg_pula_equivalent().doubleValue());
						R13cell19.setCellStyle(numberStyle);
					} else {
						R13cell19.setCellValue("");
						R13cell19.setCellStyle(textStyle);
					}

// R14 Col B
					row = sheet.getRow(13);
					Cell R14cell1 = row.createCell(1);
					if (record.getR14_ex_rate_buy() != null) {
						R14cell1.setCellValue(record.getR14_ex_rate_buy().doubleValue());
						R14cell1.setCellStyle(rateStyle);
					} else {
						R14cell1.setCellValue("");
						R14cell1.setCellStyle(textStyle);
					}

// R14 Col C
					Cell R14cell2 = row.createCell(2);
					if (record.getR14_ex_rate_mid() != null) {
						R14cell2.setCellValue(record.getR14_ex_rate_mid().doubleValue());
						R14cell2.setCellStyle(rateStyle);
					} else {
						R14cell2.setCellValue("");
						R14cell2.setCellStyle(textStyle);
					}

// R14 Col D
					Cell R14cell3 = row.createCell(3);
					if (record.getR14_ex_rate_sell() != null) {
						R14cell3.setCellValue(record.getR14_ex_rate_sell().doubleValue());
						R14cell3.setCellStyle(rateStyle);
					} else {
						R14cell3.setCellValue("");
						R14cell3.setCellStyle(textStyle);
					}

// R14 Col E
					Cell R14cell4 = row.createCell(4);
					if (record.getR14_current() != null) {
						R14cell4.setCellValue(record.getR14_current().doubleValue());
						R14cell4.setCellStyle(numberStyle);
					} else {
						R14cell4.setCellValue("");
						R14cell1.setCellStyle(textStyle);
					}

// R14 Col F
					Cell R14cell5 = row.createCell(5);
					if (record.getR14_call() != null) {
						R14cell5.setCellValue(record.getR14_call().doubleValue());
						R14cell5.setCellStyle(numberStyle);
					} else {
						R14cell5.setCellValue("");
						R14cell5.setCellStyle(textStyle);
					}

// R14 Col G
					Cell R14cell6 = row.createCell(6);
					if (record.getR14_savings() != null) {
						R14cell6.setCellValue(record.getR14_savings().doubleValue());
						R14cell6.setCellStyle(numberStyle);
					} else {
						R14cell6.setCellValue("");
						R14cell6.setCellStyle(textStyle);

					}

// R14 Col H
					Cell R14cell7 = row.createCell(7);
					if (record.getR14_notice_0to31() != null) {
						R14cell7.setCellValue(record.getR14_notice_0to31().doubleValue());
						R14cell7.setCellStyle(numberStyle);
					} else {
						R14cell7.setCellValue("");
						R14cell7.setCellStyle(textStyle);

					}

// R14 Col I
					Cell R14cell8 = row.createCell(8);
					if (record.getR14_notice_32to88() != null) {
						R14cell8.setCellValue(record.getR14_notice_32to88().doubleValue());
						R14cell8.setCellStyle(numberStyle);
					} else {
						R14cell8.setCellValue("");
						R14cell8.setCellStyle(textStyle);
					}

// R14 Col J
					Cell R14cell9 = row.createCell(9);
					if (record.getR14_fix_depo_91_day_depo() != null) {
						R14cell9.setCellValue(record.getR14_fix_depo_91_day_depo().doubleValue());
						R14cell9.setCellStyle(numberStyle);
					} else {
						R14cell9.setCellValue("");
						R14cell9.setCellStyle(textStyle);
					}

// R14 Col K
					Cell R14cell10 = row.createCell(10);
					if (record.getR14_fix_depo_1to2() != null) {
						R14cell10.setCellValue(record.getR14_fix_depo_1to2().doubleValue());
						R14cell10.setCellStyle(numberStyle);
					} else {
						R14cell10.setCellValue("");
						R14cell10.setCellStyle(textStyle);
					}

// R14 Col L
					Cell R14cell11 = row.createCell(11);
					if (record.getR14_fix_depo_4to6() != null) {
						R14cell11.setCellValue(record.getR14_fix_depo_4to6().doubleValue());
						R14cell11.setCellStyle(numberStyle);
					} else {
						R14cell11.setCellValue("");
						R14cell11.setCellStyle(textStyle);
					}

// R14 Col M
					Cell R14cell12 = row.createCell(12);
					if (record.getR14_fix_depo_7to12() != null) {
						R14cell12.setCellValue(record.getR14_fix_depo_7to12().doubleValue());
						R14cell12.setCellStyle(numberStyle);
					} else {
						R14cell12.setCellValue("");
						R14cell12.setCellStyle(textStyle);
					}

// R14 Col N
					Cell R14cell13 = row.createCell(13);
					if (record.getR14_fix_depo_13to18() != null) {
						R14cell13.setCellValue(record.getR14_fix_depo_13to18().doubleValue());
						R14cell13.setCellStyle(numberStyle);
					} else {
						R14cell13.setCellValue("");
						R14cell13.setCellStyle(textStyle);
					}

// R14 Col O
					Cell R14cell14 = row.createCell(14);
					if (record.getR14_fix_depo_19to24() != null) {
						R14cell14.setCellValue(record.getR14_fix_depo_19to24().doubleValue());
						R14cell14.setCellStyle(numberStyle);
					} else {
						R14cell14.setCellValue("");
						R14cell14.setCellStyle(textStyle);
					}

// R14 Col P
					Cell R14cell15 = row.createCell(15);
					if (record.getR14_fix_depo_over24() != null) {
						R14cell15.setCellValue(record.getR14_fix_depo_over24().doubleValue());
						R14cell15.setCellStyle(numberStyle);
					} else {
						R14cell15.setCellValue("");
						R14cell15.setCellStyle(textStyle);
					}

// R14 Col Q
					Cell R14cell16 = row.createCell(16);
					if (record.getR14_cer_of_depo() != null) {
						R14cell16.setCellValue(record.getR14_cer_of_depo().doubleValue());
						R14cell16.setCellStyle(numberStyle);
					} else {
						R14cell16.setCellValue("");
						R14cell16.setCellStyle(textStyle);
					}

// R14 Col S
					Cell R14cell18 = row.createCell(18);
					if (record.getR14_pula_equivalent() != null) {
						R14cell18.setCellValue(record.getR14_pula_equivalent().doubleValue());
						R14cell18.setCellStyle(numberStyle);
					} else {
						R14cell18.setCellValue("");
						R14cell18.setCellStyle(textStyle);
					}

// R14 Col T
					Cell R14cell19 = row.createCell(19);
					if (record.getR14_avg_pula_equivalent() != null) {
						R14cell19.setCellValue(record.getR14_avg_pula_equivalent().doubleValue());
						R14cell19.setCellStyle(numberStyle);
					} else {
						R14cell19.setCellValue("");
						R14cell19.setCellStyle(textStyle);
					}

// R15 Col B
					row = sheet.getRow(14);
					Cell R15cell1 = row.createCell(1);
					if (record.getR15_ex_rate_buy() != null) {
						R15cell1.setCellValue(record.getR15_ex_rate_buy().doubleValue());
						R15cell1.setCellStyle(rateStyle);
					} else {
						R15cell1.setCellValue("");
						R15cell1.setCellStyle(textStyle);
					}

// R15 Col C
					Cell R15cell2 = row.createCell(2);
					if (record.getR15_ex_rate_mid() != null) {
						R15cell2.setCellValue(record.getR15_ex_rate_mid().doubleValue());
						R15cell2.setCellStyle(rateStyle);
					} else {
						R15cell2.setCellValue("");
						R15cell2.setCellStyle(textStyle);
					}

// R15 Col D
					Cell R15cell3 = row.createCell(3);
					if (record.getR15_ex_rate_sell() != null) {
						R15cell3.setCellValue(record.getR15_ex_rate_sell().doubleValue());
						R15cell3.setCellStyle(rateStyle);
					} else {
						R15cell3.setCellValue("");
						R15cell3.setCellStyle(textStyle);
					}

// R15 Col E
					Cell R15cell4 = row.createCell(4);
					if (record.getR15_current() != null) {
						R15cell4.setCellValue(record.getR15_current().doubleValue());
						R15cell4.setCellStyle(numberStyle);
					} else {
						R15cell4.setCellValue("");
						R15cell1.setCellStyle(textStyle);
					}

// R15 Col F
					Cell R15cell5 = row.createCell(5);
					if (record.getR15_call() != null) {
						R15cell5.setCellValue(record.getR15_call().doubleValue());
						R15cell5.setCellStyle(numberStyle);
					} else {
						R15cell5.setCellValue("");
						R15cell5.setCellStyle(textStyle);
					}

// R15 Col G
					Cell R15cell6 = row.createCell(6);
					if (record.getR15_savings() != null) {
						R15cell6.setCellValue(record.getR15_savings().doubleValue());
						R15cell6.setCellStyle(numberStyle);
					} else {
						R15cell6.setCellValue("");
						R15cell6.setCellStyle(textStyle);

					}

// R15 Col H
					Cell R15cell7 = row.createCell(7);
					if (record.getR15_notice_0to31() != null) {
						R15cell7.setCellValue(record.getR15_notice_0to31().doubleValue());
						R15cell7.setCellStyle(numberStyle);
					} else {
						R15cell7.setCellValue("");
						R15cell7.setCellStyle(textStyle);

					}

// R15 Col I
					Cell R15cell8 = row.createCell(8);
					if (record.getR15_notice_32to88() != null) {
						R15cell8.setCellValue(record.getR15_notice_32to88().doubleValue());
						R15cell8.setCellStyle(numberStyle);
					} else {
						R15cell8.setCellValue("");
						R15cell8.setCellStyle(textStyle);
					}

// R15 Col J
					Cell R15cell9 = row.createCell(9);
					if (record.getR15_fix_depo_91_day_depo() != null) {
						R15cell9.setCellValue(record.getR15_fix_depo_91_day_depo().doubleValue());
						R15cell9.setCellStyle(numberStyle);
					} else {
						R15cell9.setCellValue("");
						R15cell9.setCellStyle(textStyle);
					}

// R15 Col K
					Cell R15cell10 = row.createCell(10);
					if (record.getR15_fix_depo_1to2() != null) {
						R15cell10.setCellValue(record.getR15_fix_depo_1to2().doubleValue());
						R15cell10.setCellStyle(numberStyle);
					} else {
						R15cell10.setCellValue("");
						R15cell10.setCellStyle(textStyle);
					}

// R15 Col L
					Cell R15cell11 = row.createCell(11);
					if (record.getR15_fix_depo_4to6() != null) {
						R15cell11.setCellValue(record.getR15_fix_depo_4to6().doubleValue());
						R15cell11.setCellStyle(numberStyle);
					} else {
						R15cell11.setCellValue("");
						R15cell11.setCellStyle(textStyle);
					}

// R15 Col M
					Cell R15cell12 = row.createCell(12);
					if (record.getR15_fix_depo_7to12() != null) {
						R15cell12.setCellValue(record.getR15_fix_depo_7to12().doubleValue());
						R15cell12.setCellStyle(numberStyle);
					} else {
						R15cell12.setCellValue("");
						R15cell12.setCellStyle(textStyle);
					}

// R15 Col N
					Cell R15cell13 = row.createCell(13);
					if (record.getR15_fix_depo_13to18() != null) {
						R15cell13.setCellValue(record.getR15_fix_depo_13to18().doubleValue());
						R15cell13.setCellStyle(numberStyle);
					} else {
						R15cell13.setCellValue("");
						R15cell13.setCellStyle(textStyle);
					}

// R15 Col O
					Cell R15cell14 = row.createCell(14);
					if (record.getR15_fix_depo_19to24() != null) {
						R15cell14.setCellValue(record.getR15_fix_depo_19to24().doubleValue());
						R15cell14.setCellStyle(numberStyle);
					} else {
						R15cell14.setCellValue("");
						R15cell14.setCellStyle(textStyle);
					}

// R15 Col P
					Cell R15cell15 = row.createCell(15);
					if (record.getR15_fix_depo_over24() != null) {
						R15cell15.setCellValue(record.getR15_fix_depo_over24().doubleValue());
						R15cell15.setCellStyle(numberStyle);
					} else {
						R15cell15.setCellValue("");
						R15cell15.setCellStyle(textStyle);
					}

// R15 Col Q
					Cell R15cell16 = row.createCell(16);
					if (record.getR15_cer_of_depo() != null) {
						R15cell16.setCellValue(record.getR15_cer_of_depo().doubleValue());
						R15cell16.setCellStyle(numberStyle);
					} else {
						R15cell16.setCellValue("");
						R15cell16.setCellStyle(textStyle);
					}

// R15 Col S
					Cell R15cell18 = row.createCell(18);
					if (record.getR15_pula_equivalent() != null) {
						R15cell18.setCellValue(record.getR15_pula_equivalent().doubleValue());
						R15cell18.setCellStyle(numberStyle);
					} else {
						R15cell18.setCellValue("");
						R15cell18.setCellStyle(textStyle);
					}

// R15 Col T
					Cell R15cell19 = row.createCell(19);
					if (record.getR15_avg_pula_equivalent() != null) {
						R15cell19.setCellValue(record.getR15_avg_pula_equivalent().doubleValue());
						R15cell19.setCellStyle(numberStyle);
					} else {
						R15cell19.setCellValue("");
						R15cell19.setCellStyle(textStyle);
					}

// R16 Col B
					row = sheet.getRow(15);
					Cell R16cell1 = row.createCell(1);
					if (record.getR16_ex_rate_buy() != null) {
						R16cell1.setCellValue(record.getR16_ex_rate_buy().doubleValue());
						R16cell1.setCellStyle(rateStyle);
					} else {
						R16cell1.setCellValue("");
						R16cell1.setCellStyle(textStyle);
					}

// R16 Col C
					Cell R16cell2 = row.createCell(2);
					if (record.getR16_ex_rate_mid() != null) {
						R16cell2.setCellValue(record.getR16_ex_rate_mid().doubleValue());
						R16cell2.setCellStyle(rateStyle);
					} else {
						R16cell2.setCellValue("");
						R16cell2.setCellStyle(textStyle);
					}

// R16 Col D
					Cell R16cell3 = row.createCell(3);
					if (record.getR16_ex_rate_sell() != null) {
						R16cell3.setCellValue(record.getR16_ex_rate_sell().doubleValue());
						R16cell3.setCellStyle(rateStyle);
					} else {
						R16cell3.setCellValue("");
						R16cell3.setCellStyle(textStyle);
					}

// R16 Col E
					Cell R16cell4 = row.createCell(4);
					if (record.getR16_current() != null) {
						R16cell4.setCellValue(record.getR16_current().doubleValue());
						R16cell4.setCellStyle(numberStyle);
					} else {
						R16cell4.setCellValue("");
						R16cell1.setCellStyle(textStyle);
					}

// R16 Col F
					Cell R16cell5 = row.createCell(5);
					if (record.getR16_call() != null) {
						R16cell5.setCellValue(record.getR16_call().doubleValue());
						R16cell5.setCellStyle(numberStyle);
					} else {
						R16cell5.setCellValue("");
						R16cell5.setCellStyle(textStyle);
					}

// R16 Col G
					Cell R16cell6 = row.createCell(6);
					if (record.getR16_savings() != null) {
						R16cell6.setCellValue(record.getR16_savings().doubleValue());
						R16cell6.setCellStyle(numberStyle);
					} else {
						R16cell6.setCellValue("");
						R16cell6.setCellStyle(textStyle);

					}

// R16 Col H
					Cell R16cell7 = row.createCell(7);
					if (record.getR16_notice_0to31() != null) {
						R16cell7.setCellValue(record.getR16_notice_0to31().doubleValue());
						R16cell7.setCellStyle(numberStyle);
					} else {
						R16cell7.setCellValue("");
						R16cell7.setCellStyle(textStyle);

					}

// R16 Col I
					Cell R16cell8 = row.createCell(8);
					if (record.getR16_notice_32to88() != null) {
						R16cell8.setCellValue(record.getR16_notice_32to88().doubleValue());
						R16cell8.setCellStyle(numberStyle);
					} else {
						R16cell8.setCellValue("");
						R16cell8.setCellStyle(textStyle);
					}

// R16 Col J
					Cell R16cell9 = row.createCell(9);
					if (record.getR16_fix_depo_91_day_depo() != null) {
						R16cell9.setCellValue(record.getR16_fix_depo_91_day_depo().doubleValue());
						R16cell9.setCellStyle(numberStyle);
					} else {
						R16cell9.setCellValue("");
						R16cell9.setCellStyle(textStyle);
					}

// R16 Col K
					Cell R16cell10 = row.createCell(10);
					if (record.getR16_fix_depo_1to2() != null) {
						R16cell10.setCellValue(record.getR16_fix_depo_1to2().doubleValue());
						R16cell10.setCellStyle(numberStyle);
					} else {
						R16cell10.setCellValue("");
						R16cell10.setCellStyle(textStyle);
					}

// R16 Col L
					Cell R16cell11 = row.createCell(11);
					if (record.getR16_fix_depo_4to6() != null) {
						R16cell11.setCellValue(record.getR16_fix_depo_4to6().doubleValue());
						R16cell11.setCellStyle(numberStyle);
					} else {
						R16cell11.setCellValue("");
						R16cell11.setCellStyle(textStyle);
					}

// R16 Col M
					Cell R16cell12 = row.createCell(12);
					if (record.getR16_fix_depo_7to12() != null) {
						R16cell12.setCellValue(record.getR16_fix_depo_7to12().doubleValue());
						R16cell12.setCellStyle(numberStyle);
					} else {
						R16cell12.setCellValue("");
						R16cell12.setCellStyle(textStyle);
					}

// R16 Col N
					Cell R16cell13 = row.createCell(13);
					if (record.getR16_fix_depo_13to18() != null) {
						R16cell13.setCellValue(record.getR16_fix_depo_13to18().doubleValue());
						R16cell13.setCellStyle(numberStyle);
					} else {
						R16cell13.setCellValue("");
						R16cell13.setCellStyle(textStyle);
					}

// R16 Col O
					Cell R16cell14 = row.createCell(14);
					if (record.getR16_fix_depo_19to24() != null) {
						R16cell14.setCellValue(record.getR16_fix_depo_19to24().doubleValue());
						R16cell14.setCellStyle(numberStyle);
					} else {
						R16cell14.setCellValue("");
						R16cell14.setCellStyle(textStyle);
					}

// R16 Col P
					Cell R16cell15 = row.createCell(15);
					if (record.getR16_fix_depo_over24() != null) {
						R16cell15.setCellValue(record.getR16_fix_depo_over24().doubleValue());
						R16cell15.setCellStyle(numberStyle);
					} else {
						R16cell15.setCellValue("");
						R16cell15.setCellStyle(textStyle);

					}

// R16 Col Q
					Cell R16cell16 = row.createCell(16);
					if (record.getR16_cer_of_depo() != null) {
						R16cell16.setCellValue(record.getR16_cer_of_depo().doubleValue());
						R16cell16.setCellStyle(numberStyle);
					} else {
						R16cell16.setCellValue("");
						R16cell16.setCellStyle(textStyle);
					}

// R16 Col S
					Cell R16cell18 = row.createCell(18);
					if (record.getR16_pula_equivalent() != null) {
						R16cell18.setCellValue(record.getR16_pula_equivalent().doubleValue());
						R16cell18.setCellStyle(numberStyle);
					} else {
						R16cell18.setCellValue("");
						R16cell18.setCellStyle(textStyle);
					}

// R16 Col T
					Cell R16cell19 = row.createCell(19);
					if (record.getR16_avg_pula_equivalent() != null) {
						R16cell19.setCellValue(record.getR16_avg_pula_equivalent().doubleValue());
						R16cell19.setCellStyle(numberStyle);
					} else {
						R16cell19.setCellValue("");
						R16cell19.setCellStyle(textStyle);
					}

// R17 Col B
					row = sheet.getRow(16);
					Cell R17cell1 = row.createCell(1);
					if (record.getR17_ex_rate_buy() != null) {
						R17cell1.setCellValue(record.getR17_ex_rate_buy().doubleValue());
						R17cell1.setCellStyle(numberStyle);
					} else {
						R17cell1.setCellValue("");
						R17cell1.setCellStyle(textStyle);
					}

// R17 Col C
					Cell R17cell2 = row.createCell(2);
					if (record.getR17_ex_rate_mid() != null) {
						R17cell2.setCellValue(record.getR17_ex_rate_mid().doubleValue());
						R17cell2.setCellStyle(numberStyle);
					} else {
						R17cell2.setCellValue("");
						R17cell2.setCellStyle(textStyle);
					}

// R17 Col D
					Cell R17cell3 = row.createCell(3);
					if (record.getR17_ex_rate_sell() != null) {
						R17cell3.setCellValue(record.getR17_ex_rate_sell().doubleValue());
						R17cell3.setCellStyle(numberStyle);
					} else {
						R17cell3.setCellValue("");
						R17cell3.setCellStyle(textStyle);
					}

// R18 Col B
					row = sheet.getRow(17);
					Cell R18cell1 = row.createCell(1);
					if (record.getR18_ex_rate_buy() != null) {
						R18cell1.setCellValue(record.getR18_ex_rate_buy().doubleValue());
						R18cell1.setCellStyle(numberStyle);
					} else {
						R18cell1.setCellValue("");
						R18cell1.setCellStyle(textStyle);
					}

// R18 Col C
					Cell R18cell2 = row.createCell(2);
					if (record.getR18_ex_rate_mid() != null) {
						R18cell2.setCellValue(record.getR18_ex_rate_mid().doubleValue());
						R18cell2.setCellStyle(numberStyle);
					} else {
						R18cell2.setCellValue("");
						R18cell2.setCellStyle(textStyle);
					}

// R18 Col D
					Cell R18cell3 = row.createCell(3);
					if (record.getR18_ex_rate_sell() != null) {
						R18cell3.setCellValue(record.getR18_ex_rate_sell().doubleValue());
						R18cell3.setCellStyle(numberStyle);
					} else {
						R18cell3.setCellValue("");
						R18cell3.setCellStyle(textStyle);
					}

// R18 Col E
					Cell R18cell4 = row.createCell(4);
					if (record.getR18_current() != null) {
						R18cell4.setCellValue(record.getR18_current().doubleValue());
						R18cell4.setCellStyle(numberStyle);
					} else {
						R18cell4.setCellValue("");
						R18cell1.setCellStyle(textStyle);
					}

// R18 Col F
					Cell R18cell5 = row.createCell(5);
					if (record.getR18_call() != null) {
						R18cell5.setCellValue(record.getR18_call().doubleValue());
						R18cell5.setCellStyle(numberStyle);
					} else {
						R18cell5.setCellValue("");
						R18cell5.setCellStyle(textStyle);
					}

// R18 Col G
					Cell R18cell6 = row.createCell(6);
					if (record.getR18_savings() != null) {
						R18cell6.setCellValue(record.getR18_savings().doubleValue());
						R18cell6.setCellStyle(numberStyle);
					} else {
						R18cell6.setCellValue("");
						R18cell6.setCellStyle(textStyle);

					}

// R18 Col H
					Cell R18cell7 = row.createCell(7);
					if (record.getR18_notice_0to31() != null) {
						R18cell7.setCellValue(record.getR18_notice_0to31().doubleValue());
						R18cell7.setCellStyle(numberStyle);
					} else {
						R18cell7.setCellValue("");
						R18cell7.setCellStyle(textStyle);

					}

// R18 Col I
					Cell R18cell8 = row.createCell(8);
					if (record.getR18_notice_32to88() != null) {
						R18cell8.setCellValue(record.getR18_notice_32to88().doubleValue());
						R18cell8.setCellStyle(numberStyle);
					} else {
						R18cell8.setCellValue("");
						R18cell8.setCellStyle(textStyle);
					}

// R18 Col J
					Cell R18cell9 = row.createCell(9);
					if (record.getR18_fix_depo_91_day_depo() != null) {
						R18cell9.setCellValue(record.getR18_fix_depo_91_day_depo().doubleValue());
						R18cell9.setCellStyle(numberStyle);
					} else {
						R18cell9.setCellValue("");
						R18cell9.setCellStyle(textStyle);
					}

// R18 Col K
					Cell R18cell10 = row.createCell(10);
					if (record.getR18_fix_depo_1to2() != null) {
						R18cell10.setCellValue(record.getR18_fix_depo_1to2().doubleValue());
						R18cell10.setCellStyle(numberStyle);
					} else {
						R18cell10.setCellValue("");
						R18cell10.setCellStyle(textStyle);
					}

// R18 Col L
					Cell R18cell11 = row.createCell(11);
					if (record.getR18_fix_depo_4to6() != null) {
						R18cell11.setCellValue(record.getR18_fix_depo_4to6().doubleValue());
						R18cell11.setCellStyle(numberStyle);
					} else {
						R18cell11.setCellValue("");
						R18cell11.setCellStyle(textStyle);
					}

// R18 Col M
					Cell R18cell12 = row.createCell(12);
					if (record.getR18_fix_depo_7to12() != null) {
						R18cell12.setCellValue(record.getR18_fix_depo_7to12().doubleValue());
						R18cell12.setCellStyle(numberStyle);
					} else {
						R18cell12.setCellValue("");
						R18cell12.setCellStyle(textStyle);
					}

// R18 Col N
					Cell R18cell13 = row.createCell(13);
					if (record.getR18_fix_depo_13to18() != null) {
						R18cell13.setCellValue(record.getR18_fix_depo_13to18().doubleValue());
						R18cell13.setCellStyle(numberStyle);
					} else {
						R18cell13.setCellValue("");
						R18cell13.setCellStyle(textStyle);
					}

// R18 Col O
					Cell R18cell14 = row.createCell(14);
					if (record.getR18_fix_depo_19to24() != null) {
						R18cell14.setCellValue(record.getR18_fix_depo_19to24().doubleValue());
						R18cell14.setCellStyle(numberStyle);
					} else {
						R18cell14.setCellValue("");
						R18cell14.setCellStyle(textStyle);
					}

// R18 Col P
					Cell R18cell15 = row.createCell(15);
					if (record.getR18_fix_depo_over24() != null) {
						R18cell15.setCellValue(record.getR18_fix_depo_over24().doubleValue());
						R18cell15.setCellStyle(numberStyle);
					} else {
						R18cell15.setCellValue("");
						R18cell15.setCellStyle(textStyle);
					}

// R18 Col Q
					Cell R18cell16 = row.createCell(16);
					if (record.getR18_cer_of_depo() != null) {
						R18cell16.setCellValue(record.getR18_cer_of_depo().doubleValue());
						R18cell16.setCellStyle(numberStyle);
					} else {
						R18cell16.setCellValue("");
						R18cell16.setCellStyle(textStyle);
					}
// R18 Col R
					Cell R18cell17 = row.createCell(17);
					if (record.getR18_total() != null) {
						R18cell17.setCellValue(record.getR18_total().doubleValue());
						R18cell17.setCellStyle(numberStyle);
					} else {
						R18cell17.setCellValue("");
						R18cell17.setCellStyle(textStyle);
					}
// R18 Col S
					Cell R18cell18 = row.createCell(18);
					if (record.getR18_pula_equivalent() != null) {
						R18cell18.setCellValue(record.getR18_pula_equivalent().doubleValue());
						R18cell18.setCellStyle(numberStyle);
					} else {
						R18cell18.setCellValue("");
						R18cell18.setCellStyle(textStyle);
					}
// R18 Col S
					Cell R18cell19 = row.createCell(19);
					if (record.getR18_avg_pula_equivalent() != null) {
						R18cell19.setCellValue(record.getR18_avg_pula_equivalent().doubleValue());
						R18cell18.setCellStyle(numberStyle);
					} else {
						R18cell19.setCellValue("");
						R18cell19.setCellStyle(textStyle);
					}

//Entity 2
// R28 Col B
					row = sheet.getRow(27);
					Cell R28cell1 = row.createCell(1);
					if (record.getR28_import() != null) {
						R28cell1.setCellValue(record.getR28_import().doubleValue());
						R28cell1.setCellStyle(numberStyle);
					} else {
						R28cell1.setCellValue("");
						R28cell1.setCellStyle(textStyle);
					}
// R28 Col C
					Cell R28cell2 = row.createCell(2);
					if (record.getR28_investment() != null) {
						R28cell2.setCellValue(record.getR28_investment().doubleValue());
						R28cell2.setCellStyle(numberStyle);
					} else {
						R28cell2.setCellValue("");
						R28cell2.setCellStyle(textStyle);
					}
// R28 Col D
					Cell R28cell3 = row.createCell(3);
					if (record.getR28_other() != null) {
						R28cell3.setCellValue(record.getR28_other().doubleValue());
						R28cell3.setCellStyle(numberStyle);
					} else {
						R28cell3.setCellValue("");
						R28cell3.setCellStyle(textStyle);
					}
// R29 Col B
					row = sheet.getRow(28);
					Cell R29cell1 = row.createCell(1);
					if (record.getR29_import() != null) {
						R29cell1.setCellValue(record.getR29_import().doubleValue());
						R29cell1.setCellStyle(numberStyle);
					} else {
						R29cell1.setCellValue("");
						R29cell1.setCellStyle(textStyle);
					}
// R29 Col C
					Cell R29cell2 = row.createCell(2);
					if (record.getR29_investment() != null) {
						R29cell2.setCellValue(record.getR29_investment().doubleValue());
						R29cell2.setCellStyle(numberStyle);
					} else {
						R29cell2.setCellValue("");
						R29cell2.setCellStyle(textStyle);
					}
// R29 Col D
					Cell R29cell3 = row.createCell(3);
					if (record.getR29_other() != null) {
						R29cell3.setCellValue(record.getR29_other().doubleValue());
						R29cell3.setCellStyle(numberStyle);
					} else {
						R29cell3.setCellValue("");
						R29cell3.setCellStyle(textStyle);
					}

// R30 Col B
					row = sheet.getRow(29);
					Cell R30cell1 = row.createCell(1);
					if (record.getR30_import() != null) {
						R30cell1.setCellValue(record.getR30_import().doubleValue());
						R30cell1.setCellStyle(numberStyle);
					} else {
						R30cell1.setCellValue("");
						R30cell1.setCellStyle(textStyle);
					}
// R30 Col C
					Cell R30cell2 = row.createCell(2);
					if (record.getR30_investment() != null) {
						R30cell2.setCellValue(record.getR30_investment().doubleValue());
						R30cell2.setCellStyle(numberStyle);
					} else {
						R30cell2.setCellValue("");
						R30cell2.setCellStyle(textStyle);
					}
// R30 Col D
					Cell R30cell3 = row.createCell(3);
					if (record.getR30_other() != null) {
						R30cell3.setCellValue(record.getR30_other().doubleValue());
						R30cell3.setCellStyle(numberStyle);
					} else {
						R30cell3.setCellValue("");
						R30cell3.setCellStyle(textStyle);
					}
// R31 Col B
					row = sheet.getRow(30);
					Cell R31cell1 = row.createCell(1);
					if (record.getR31_import() != null) {
						R31cell1.setCellValue(record.getR31_import().doubleValue());
						R31cell1.setCellStyle(numberStyle);
					} else {
						R31cell1.setCellValue("");
						R31cell1.setCellStyle(textStyle);
					}
// R31 Col C
					Cell R31cell2 = row.createCell(2);
					if (record.getR31_investment() != null) {
						R31cell2.setCellValue(record.getR31_investment().doubleValue());
						R31cell2.setCellStyle(numberStyle);
					} else {
						R31cell2.setCellValue("");
						R31cell2.setCellStyle(textStyle);
					}
// R31 Col D
					Cell R31cell3 = row.createCell(3);
					if (record.getR31_other() != null) {
						R31cell3.setCellValue(record.getR31_other().doubleValue());
						R31cell3.setCellStyle(numberStyle);
					} else {
						R31cell3.setCellValue("");
						R31cell3.setCellStyle(textStyle);
					}
// R32 Col B
					row = sheet.getRow(31);
					Cell R32cell1 = row.createCell(1);
					if (record.getR32_import() != null) {
						R32cell1.setCellValue(record.getR32_import().doubleValue());
						R32cell1.setCellStyle(numberStyle);
					} else {
						R32cell1.setCellValue("");
						R32cell1.setCellStyle(textStyle);
					}
// R32 Col C
					Cell R32cell2 = row.createCell(2);
					if (record.getR32_investment() != null) {
						R32cell2.setCellValue(record.getR32_investment().doubleValue());
						R32cell2.setCellStyle(numberStyle);
					} else {
						R32cell2.setCellValue("");
						R32cell2.setCellStyle(textStyle);
					}
// R32 Col D
					Cell R32cell3 = row.createCell(3);
					if (record.getR32_other() != null) {
						R32cell3.setCellValue(record.getR32_other().doubleValue());
						R32cell3.setCellStyle(numberStyle);
					} else {
						R32cell3.setCellValue("");
						R32cell3.setCellStyle(textStyle);
					}
//// R33 Col B
//					row = sheet.getRow(32);
//					Cell R33cell1 = row.createCell(1);
//					if (record.getR33_import() != null) {
//						R33cell1.setCellValue(record.getR33_import().doubleValue());
//						R33cell1.setCellStyle(numberStyle);
//					} else {
//						R33cell1.setCellValue("");
//						R33cell1.setCellStyle(textStyle);
//					}
//// R33 Col C
//					Cell R33cell2 = row.createCell(2);
//					if (record.getR33_investment() != null) {
//						R33cell2.setCellValue(record.getR33_investment().doubleValue());
//						R33cell2.setCellStyle(numberStyle);
//					} else {
//						R33cell2.setCellValue("");
//						R33cell2.setCellStyle(textStyle);
//					}
//// R33 Col D
//					Cell R33cell3 = row.createCell(3);
//					if (record.getR33_other() != null) {
//						R33cell3.setCellValue(record.getR33_other().doubleValue());
//						R33cell3.setCellStyle(numberStyle);
//					} else {
//						R33cell3.setCellValue("");
//						R33cell3.setCellStyle(textStyle);
//					}

//Entity 3

					row = sheet.getRow(27);
					Cell R28cell1e3 = row.createCell(8);
					if (record.getR28_residents() != null) {
						R28cell1e3.setCellValue(record.getR28_residents().doubleValue());
						R28cell1e3.setCellStyle(numberStyle);
					} else {
						R28cell1e3.setCellValue("");
						R28cell1e3.setCellStyle(textStyle);
					}
// R28 Col C
					Cell R28cell2e3 = row.createCell(10);
					if (record.getR28_non_residents() != null) {
						R28cell2e3.setCellValue(record.getR28_non_residents().doubleValue());
						R28cell2e3.setCellStyle(numberStyle);
					} else {
						R28cell2e3.setCellValue("");
						R28cell2e3.setCellStyle(textStyle);
					}
// R29 Col B
					row = sheet.getRow(28);
					Cell R29cell1e3 = row.createCell(8);
					if (record.getR29_residents() != null) {
						R29cell1e3.setCellValue(record.getR29_residents().doubleValue());
						R29cell1e3.setCellStyle(numberStyle);
					} else {
						R29cell1e3.setCellValue("");
						R29cell1e3.setCellStyle(textStyle);
					}
// R29 Col C
					Cell R29cell2e3 = row.createCell(10);
					if (record.getR29_non_residents() != null) {
						R29cell2e3.setCellValue(record.getR29_non_residents().doubleValue());
						R29cell2e3.setCellStyle(numberStyle);
					} else {
						R29cell2e3.setCellValue("");
						R29cell2e3.setCellStyle(textStyle);
					}
// R30 Col B
					row = sheet.getRow(29);
					Cell R30cell1e3 = row.createCell(8);
					if (record.getR30_residents() != null) {
						R30cell1e3.setCellValue(record.getR30_residents().doubleValue());
						R30cell1e3.setCellStyle(numberStyle);
					} else {
						R30cell1e3.setCellValue("");
						R30cell1e3.setCellStyle(textStyle);
					}
// R30 Col C
					Cell R30cell2e3 = row.createCell(10);
					if (record.getR30_non_residents() != null) {
						R30cell2e3.setCellValue(record.getR30_non_residents().doubleValue());
						R30cell2e3.setCellStyle(numberStyle);
					} else {
						R30cell2e3.setCellValue("");
						R30cell2e3.setCellStyle(textStyle);
					}
// R31 Col B
					row = sheet.getRow(30);
					Cell R31cell1e3 = row.createCell(8);
					if (record.getR31_residents() != null) {
						R31cell1e3.setCellValue(record.getR31_residents().doubleValue());
						R31cell1e3.setCellStyle(numberStyle);
					} else {
						R31cell1e3.setCellValue("");
						R31cell1e3.setCellStyle(textStyle);
					}
// R31 Col C
					Cell R31cell2e3 = row.createCell(10);
					if (record.getR31_non_residents() != null) {
						R31cell2e3.setCellValue(record.getR31_non_residents().doubleValue());
						R31cell2e3.setCellStyle(numberStyle);
					} else {
						R31cell2e3.setCellValue("");
						R31cell2e3.setCellStyle(textStyle);
					}

// R32 Col B
					row = sheet.getRow(31);
					Cell R32cell1e3 = row.createCell(8);
					if (record.getR32_residents() != null) {
						R32cell1e3.setCellValue(record.getR32_residents().doubleValue());
						R32cell1e3.setCellStyle(numberStyle);
					} else {
						R32cell1e3.setCellValue("");
						R32cell1e3.setCellStyle(textStyle);
					}
// R32 Col C
					Cell R32cell2e3 = row.createCell(10);
					if (record.getR32_non_residents() != null) {
						R32cell2e3.setCellValue(record.getR32_non_residents().doubleValue());
						R32cell2e3.setCellStyle(numberStyle);
					} else {
						R32cell2e3.setCellValue("");
						R32cell2e3.setCellStyle(textStyle);
					}
//// R33 Col B
//					row = sheet.getRow(32);
//					Cell R33cell1e3 = row.createCell(8);
//					if (record.getR33_residents() != null) {
//						R33cell1e3.setCellValue(record.getR33_residents().doubleValue());
//						R33cell1e3.setCellStyle(numberStyle);
//					} else {
//						R33cell1e3.setCellValue("");
//						R33cell1e3.setCellStyle(textStyle);
//					}
//// R33 Col C
//					Cell R33cell2e3 = row.createCell(10);
//					if (record.getR33_non_residents() != null) {
//						R33cell2e3.setCellValue(record.getR33_non_residents().doubleValue());
//						R33cell2e3.setCellStyle(numberStyle);
//					} else {
//						R33cell2e3.setCellValue("");
//						R33cell2e3.setCellStyle(textStyle);
//					}

				}
				workbook.setForceFormulaRecalculation(true);
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());
			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_DEP3 EMAIL ARCHIVAL SUMMARY", null,
						"M_DEP3_ARCHIVALTABLE_SUMMARY");
			}
			return out.toByteArray();
		}
	}

//	// Resub Format excel
//	public byte[] BRRS_M_DEP3ResubExcel(String filename, String reportId, String fromdate, String todate,
//			String currency, String dtltype, String type, String format, BigDecimal version) throws Exception {
//
//		logger.info("Service: Starting Excel generation process in memory for RESUB (Format) Excel.");
//
//		if ("email".equalsIgnoreCase(format) && version != null) {
//			logger.info("Service: Generating RESUB report for version {}", version);
//
//			try {
//				// ✅ Redirecting to Resub Excel
//				return BRRS_M_DEP3ResubEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
//						version);
//
//			} catch (ParseException e) {
//				logger.error("Invalid report date format: {}", fromdate, e);
//				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
//			}
//		}
//
//		List<M_DEP3_Resub_Summary_Entity> dataList = brrs_M_DEP3_resub_summary_repo
//				.getdatabydateListarchival(dateformat.parse(todate), version);
//		List<M_DEP3_Resub_Archival_Summary_Entity> dataList1 = brrs_M_DEP3_resub_Archival_summary_repo
//				.getdatabydateListarchival(dateformat.parse(todate), version);
//
//		if (dataList.isEmpty()) {
//			logger.warn("Service: No data found for M_DEP3 report. Returning empty result.");
//			return new byte[0];
//		}
//
//		String templateDir = env.getProperty("output.exportpathtemp");
//		String templateFileName = filename;
//		System.out.println(filename);
//		Path templatePath = Paths.get(templateDir, templateFileName);
//		System.out.println(templatePath);
//
//		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());
//
//		if (!Files.exists(templatePath)) {
//			// This specific exception will be caught by the controller.
//			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
//		}
//		if (!Files.isReadable(templatePath)) {
//			// A specific exception for permission errors.
//			throw new SecurityException(
//					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
//		}
//
//		// This try-with-resources block is perfect. It guarantees all resources are
//		// closed automatically.
//		try (InputStream templateInputStream = Files.newInputStream(templatePath);
//				Workbook workbook = WorkbookFactory.create(templateInputStream);
//				ByteArrayOutputStream out = new ByteArrayOutputStream()) {
//
//			Sheet sheet = workbook.getSheetAt(0);
//
//			// --- Style Definitions ---
//			CreationHelper createHelper = workbook.getCreationHelper();
//
//			CellStyle dateStyle = workbook.createCellStyle();
//			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
//			dateStyle.setBorderBottom(BorderStyle.THIN);
//			dateStyle.setBorderTop(BorderStyle.THIN);
//			dateStyle.setBorderLeft(BorderStyle.THIN);
//			dateStyle.setBorderRight(BorderStyle.THIN);
//
//			CellStyle textStyle = workbook.createCellStyle();
//			textStyle.setBorderBottom(BorderStyle.THIN);
//			textStyle.setBorderTop(BorderStyle.THIN);
//			textStyle.setBorderLeft(BorderStyle.THIN);
//			textStyle.setBorderRight(BorderStyle.THIN);
//
//			// Create the font
//			Font font = workbook.createFont();
//			font.setFontHeightInPoints((short) 8); // size 8
//			font.setFontName("Arial");
//
//			CellStyle numberStyle = workbook.createCellStyle();
//			// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
//			numberStyle.setBorderBottom(BorderStyle.THIN);
//			numberStyle.setBorderTop(BorderStyle.THIN);
//			numberStyle.setBorderLeft(BorderStyle.THIN);
//			numberStyle.setBorderRight(BorderStyle.THIN);
//			numberStyle.setFont(font);
//			// --- End of Style Definitions ---
//
//			int startRow = 10;
//
//			if (!dataList.isEmpty()) {
//				for (int i = 0; i < dataList.size(); i++) {
//
//					M_DEP3_Resub_Summary_Entity record = dataList.get(i);
//					M_DEP3_Resub_Archival_Summary_Entity record = dataList1.get(i);
//					System.out.println("rownumber=" + startRow + i);
//					System.out.println("rownumber=" + startRow + i);
//					Row row = sheet.getRow(startRow + i);
//					if (row == null) {
//						row = sheet.createRow(startRow + i);
//					}
////NORMAL
//
//					// R11 Col B
//            
//Cell R11cell1 = row.createCell(1);
//if (record.getR11_ex_rate_buy() != null) {
//    R11cell1.setCellValue(record.getR11_ex_rate_buy().doubleValue());
//    R11cell1.setCellStyle(numberStyle);
//} else {
//    R11cell1.setCellValue("");
//    R11cell1.setCellStyle(textStyle);
//}
//
//// R11 Col C
//Cell R11cell2 = row.createCell(2);
//if (record.getR11_ex_rate_mid() != null) {
//    R11cell2.setCellValue(record.getR11_ex_rate_mid().doubleValue());
//    R11cell2.setCellStyle(numberStyle);
//} else {
//    R11cell2.setCellValue("");
//    R11cell2.setCellStyle(textStyle);
//}
//
//// R11 Col D
//Cell R11cell3 = row.createCell(3);
//if (record.getR11_ex_rate_sell() != null) {
//    R11cell3.setCellValue(record.getR11_ex_rate_sell().doubleValue());
//    R11cell3.setCellStyle(numberStyle);
//} else {
//    R11cell3.setCellValue("");
//    R11cell3.setCellStyle(textStyle);
//}
//
//// R11 Col E
//Cell R11cell4 = row.createCell(4);
//if (record.getR11_current()!= null) {
//    R11cell4.setCellValue(record.getR11_current().doubleValue());
//    R11cell4.setCellStyle(numberStyle);
//} else {
//    R11cell4.setCellValue("");
//    R11cell1.setCellStyle(textStyle);
//}
//
//// R11 Col F
//Cell R11cell5 = row.createCell(5);
//if (record.getR11_call() != null) {
//    R11cell5.setCellValue(record.getR11_call().doubleValue());
//    R11cell5.setCellStyle(numberStyle);
//} else {
//    R11cell5.setCellValue("");
//    R11cell5.setCellStyle(textStyle);
//}
//
//// R11 Col G
//Cell R11cell6 = row.createCell(6);
//if (record.getR11_savings() != null) {
//    R11cell6.setCellValue(record.getR11_savings().doubleValue());
//    R11cell6.setCellStyle(numberStyle);
//} else {
//    R11cell6.setCellValue("");
//    R11cell6.setCellStyle(textStyle);
//	
//}
//
//// R11 Col H
//Cell R11cell7 = row.createCell(7);
//if (record.getR11_notice_0to31()!= null) {
//    R11cell7.setCellValue(record.getR11_notice_0to31().doubleValue());
//    R11cell7.setCellStyle(numberStyle);
//} else {
//    R11cell7.setCellValue("");
//    R11cell7.setCellStyle(textStyle);
//	
//}
//
//// R11 Col I
//Cell R11cell8= row.createCell(8);
//if (record.getR11_notice_32to88() != null) {
//    R11cell8.setCellValue(record.getR11_notice_32to88().doubleValue());
//    R11cell8.setCellStyle(numberStyle);
//} else {
//    R11cell8.setCellValue("");
//    R11cell8.setCellStyle(textStyle);
//}
//
//// R11 Col J
//Cell R11cell9 = row.createCell(9);
//if (record.getR11_fix_depo_91_day_depo() != null) {
//    R11cell9.setCellValue(record.getR11_fix_depo_91_day_depo().doubleValue());
//    R11cell9.setCellStyle(numberStyle);
//} else {
//    R11cell9.setCellValue("");
//    R11cell9.setCellStyle(textStyle);
//}
//
//// R11 Col K
//Cell R11cell10 = row.createCell(10);
//if (record.getR11_fix_depo_1to2() != null) {
//    R11cell10.setCellValue(record.getR11_fix_depo_1to2().doubleValue());
//    R11cell10.setCellStyle(numberStyle);
//} else {
//    R11cell10.setCellValue("");
//    R11cell10.setCellStyle(textStyle);
//}
//
//// R11 Col L
//Cell R11cell11 = row.createCell(11);
//if (record.getR11_fix_depo_4to6() != null) {
//    R11cell11.setCellValue(record.getR11_fix_depo_4to6().doubleValue());
//    R11cell11.setCellStyle(numberStyle);
//} else {
//    R11cell11.setCellValue("");
//    R11cell11.setCellStyle(textStyle);
//}
//
//// R11 Col M
//Cell R11cell12 = row.createCell(12);
//if (record.getR11_fix_depo_7to12() != null) {
//    R11cell12.setCellValue(record.getR11_fix_depo_7to12().doubleValue());
//    R11cell12.setCellStyle(numberStyle);
//} else {
//    R11cell12.setCellValue("");
//    R11cell12.setCellStyle(textStyle);
//}
//
//// R11 Col N
//Cell R11cell13 = row.createCell(13);
//if (record.getR11_fix_depo_13to18()!= null) {
//    R11cell13.setCellValue(record.getR11_fix_depo_13to18().doubleValue());
//    R11cell13.setCellStyle(numberStyle);
//} else {
//    R11cell13.setCellValue("");
//    R11cell13.setCellStyle(textStyle);
//}
//
//// R11 Col O
//Cell R11cell14 = row.createCell(14);
//if (record.getR11_fix_depo_19to24()!= null) {
//    R11cell14.setCellValue(record.getR11_fix_depo_19to24().doubleValue());
//    R11cell14.setCellStyle(numberStyle);
//} else {
//    R11cell14.setCellValue("");
//    R11cell14.setCellStyle(textStyle);
//}
//
//// R11 Col P
//Cell R11cell15 = row.createCell(15);
//if (record.getR11_fix_depo_over24()!= null) {
//    R11cell15.setCellValue(record.getR11_fix_depo_over24().doubleValue());
//    R11cell15.setCellStyle(numberStyle);
//} else {
//    R11cell15.setCellValue("");
//    R11cell15.setCellStyle(textStyle);
//}
//
//
//// R11 Col Q
//Cell R11cell16 = row.createCell(16);
//if (record.getR11_cer_of_depo()!= null) {
//    R11cell16.setCellValue(record.getR11_cer_of_depo().doubleValue());
//    R11cell16.setCellStyle(numberStyle);
//} else {
//    R11cell16.setCellValue("");
//    R11cell16.setCellStyle(textStyle);
// 
//}
//
//// R11 Col S
//Cell R11cell18 = row.createCell(18);
//if (record.getR11_pula_equivalent () != null) {
//    R11cell18.setCellValue(record.getR11_pula_equivalent().doubleValue());
//    R11cell18.setCellStyle(numberStyle);
//} else {
//    R11cell18.setCellValue("");
//    R11cell18.setCellStyle(textStyle);
//}
// 
//
//// R11 Col T
//Cell R11cell19 = row.createCell(19);
//if (record.getR11_avg_pula_equivalent ()!= null) {
//    R11cell19.setCellValue(record.getR11_avg_pula_equivalent().doubleValue());
//    R11cell19.setCellStyle(numberStyle);
//} else {
//    R11cell19.setCellValue("");
//    R11cell19.setCellStyle(textStyle);
//}
//row = sheet.getRow(11);
//// R12 Col B
//Cell R12cell1 = row.createCell(1);
//if (record.getR12_ex_rate_buy ()!= null) {
//    R12cell1.setCellValue(record.getR12_ex_rate_buy().doubleValue());
//    R12cell1.setCellStyle(numberStyle);
//} else {
//    R12cell1.setCellValue("");
//    R12cell1.setCellStyle(textStyle);
//}
//
//// R12 Col C
//Cell R12cell2 = row.createCell(2);
//if (record.getR12_ex_rate_mid() != null) {
//    R12cell2.setCellValue(record.getR12_ex_rate_mid().doubleValue());
//    R12cell2.setCellStyle(numberStyle);
//} else {
//    R12cell2.setCellValue("");
//    R12cell2.setCellStyle(textStyle);
//}
//
//// R12 Col D
//Cell R12cell3 = row.createCell(3);
//if (record.getR12_ex_rate_sell() != null) {
//    R12cell3.setCellValue(record.getR12_ex_rate_sell().doubleValue());
//    R12cell3.setCellStyle(numberStyle);
//} else {
//    R12cell3.setCellValue("");
//    R12cell3.setCellStyle(textStyle);
//}
//
//// R12 Col E
//Cell R12cell4 = row.createCell(4);
//if (record.getR12_current() != null) {
//    R12cell4.setCellValue(record.getR12_current().doubleValue());
//    R12cell4.setCellStyle(numberStyle);
//} else {
//    R12cell4.setCellValue("");
//    R12cell1.setCellStyle(textStyle);
//}
//
//// R12 Col F
//Cell R12cell5 = row.createCell(5);
//if (record.getR12_call() != null) {
//    R12cell5.setCellValue(record.getR12_call().doubleValue());
//    R12cell5.setCellStyle(numberStyle);
//} else {
//    R12cell5.setCellValue("");
//    R12cell5.setCellStyle(textStyle);
//}
//
//// R12 Col G
//Cell R12cell6 = row.createCell(6);
//if (record.getR12_savings() != null) {
//    R12cell6.setCellValue(record.getR12_savings().doubleValue());
//    R12cell6.setCellStyle(numberStyle);
//} else {
//    R12cell6.setCellValue("");
//    R12cell6.setCellStyle(textStyle);
//	
//}
//
//// R12 Col H
//Cell R12cell7 = row.createCell(7);
//if (record.getR12_notice_0to31()!= null) {
//    R12cell7.setCellValue(record.getR12_notice_0to31().doubleValue());
//    R12cell7.setCellStyle(numberStyle);
//} else {
//    R12cell7.setCellValue("");
//    R12cell7.setCellStyle(textStyle);
//	
//}
//
//// R12 Col I
//Cell R12cell8= row.createCell(8);
//if (record.getR12_notice_32to88() != null) {
//    R12cell8.setCellValue(record.getR12_notice_32to88().doubleValue());
//    R12cell8.setCellStyle(numberStyle);
//} else {
//    R12cell8.setCellValue("");
//    R12cell8.setCellStyle(textStyle);
//}
//
//// R12 Col J
//Cell R12cell9 = row.createCell(9);
//if (record.getR12_fix_depo_91_day_depo() != null) {
//    R12cell9.setCellValue(record.getR12_fix_depo_91_day_depo().doubleValue());
//    R12cell9.setCellStyle(numberStyle);
//} else {
//    R12cell9.setCellValue("");
//    R12cell9.setCellStyle(textStyle);
//}
//
//// R12 Col K
//Cell R12cell10 = row.createCell(10);
//if (record.getR12_fix_depo_1to2() != null) {
//    R12cell10.setCellValue(record.getR12_fix_depo_1to2().doubleValue());
//    R12cell10.setCellStyle(numberStyle);
//} else {
//    R12cell10.setCellValue("");
//    R12cell10.setCellStyle(textStyle);
//}
//
//// R12 Col L
//Cell R12cell11 = row.createCell(11);
//if (record.getR12_fix_depo_4to6() != null) {
//    R12cell11.setCellValue(record.getR12_fix_depo_4to6().doubleValue());
//    R12cell11.setCellStyle(numberStyle);
//} else {
//    R12cell11.setCellValue("");
//    R12cell11.setCellStyle(textStyle);
//}
//
//// R12 Col M
//Cell R12cell12 = row.createCell(12);
//if (record.getR12_fix_depo_7to12() != null) {
//    R12cell12.setCellValue(record.getR12_fix_depo_7to12().doubleValue());
//    R12cell12.setCellStyle(numberStyle);
//} else {
//    R12cell12.setCellValue("");
//    R12cell12.setCellStyle(textStyle);
//}
//
//// R12 Col N
//Cell R12cell13 = row.createCell(13);
//if (record.getR12_fix_depo_13to18()!= null) {
//    R12cell13.setCellValue(record.getR12_fix_depo_13to18().doubleValue());
//    R12cell13.setCellStyle(numberStyle);
//} else {
//    R12cell13.setCellValue("");
//    R12cell13.setCellStyle(textStyle);
//}
//
//// R12 Col O
//Cell R12cell14 = row.createCell(14);
//if (record.getR12_fix_depo_19to24()!= null) {
//    R12cell14.setCellValue(record.getR12_fix_depo_19to24().doubleValue());
//    R12cell14.setCellStyle(numberStyle);
//} else {
//    R12cell14.setCellValue("");
//    R12cell14.setCellStyle(textStyle);
//}
//
//// R12 Col P
//Cell R12cell15 = row.createCell(15);
//if (record.getR12_fix_depo_over24() != null) {
//    R12cell15.setCellValue(record.getR12_fix_depo_over24().doubleValue());
//    R12cell15.setCellStyle(numberStyle);
//} else {
//    R12cell15.setCellValue("");
//    R12cell15.setCellStyle(textStyle);
//}
//
//
//// R12 Col Q
//Cell R12cell16 = row.createCell(16);
//if (record.getR12_cer_of_depo() != null) {
//    R12cell16.setCellValue(record.getR12_cer_of_depo().doubleValue());
//    R12cell16.setCellStyle(numberStyle);
//} else {
//    R12cell16.setCellValue("");
//    R12cell16.setCellStyle(textStyle);
//}
//
//// R12 Col S
//Cell R12cell18 = row.createCell(18);
//if (record.getR12_pula_equivalent() != null) {
//    R12cell18.setCellValue(record.getR12_pula_equivalent().doubleValue());
//    R12cell18.setCellStyle(numberStyle);
//} else {
//    R12cell18.setCellValue("");
//    R12cell18.setCellStyle(textStyle);
//}
// 
//
//// R12 Col T
//Cell R12cell19 = row.createCell(19);
//if (record.getR12_avg_pula_equivalent() != null) {
//    R12cell19.setCellValue(record.getR12_avg_pula_equivalent().doubleValue());
//    R12cell19.setCellStyle(numberStyle);
//} else {
//    R12cell19.setCellValue("");
//    R12cell19.setCellStyle(textStyle);
//}
//
//// R13 Col B
//row = sheet.getRow(12);
//Cell R13cell1 = row.createCell(1);
//if (record.getR13_ex_rate_buy() != null) {
//    R13cell1.setCellValue(record.getR13_ex_rate_buy().doubleValue());
//    R13cell1.setCellStyle(numberStyle);
//} else {
//    R13cell1.setCellValue("");
//    R13cell1.setCellStyle(textStyle);
//}
//
//// R13 Col C
//Cell R13cell2 = row.createCell(2);
//if (record.getR13_ex_rate_mid() != null) {
//    R13cell2.setCellValue(record.getR13_ex_rate_mid().doubleValue());
//    R13cell2.setCellStyle(numberStyle);
//} else {
//    R13cell2.setCellValue("");
//    R13cell2.setCellStyle(textStyle);
//}
//
//// R13 Col D
//Cell R13cell3 = row.createCell(3);
//if (record.getR13_ex_rate_sell() != null) {
//    R13cell3.setCellValue(record.getR13_ex_rate_sell().doubleValue());
//    R13cell3.setCellStyle(numberStyle);
//} else {
//    R13cell3.setCellValue("");
//    R13cell3.setCellStyle(textStyle);
//}
//
//// R13 Col E
//Cell R13cell4 = row.createCell(4);
//if (record.getR13_current() != null) {
//    R13cell4.setCellValue(record.getR13_current().doubleValue());
//    R13cell4.setCellStyle(numberStyle);
//} else {
//    R13cell4.setCellValue("");
//    R13cell1.setCellStyle(textStyle);
//}
//
//// R13 Col F
//Cell R13cell5 = row.createCell(5);
//if (record.getR13_call() != null) {
//    R13cell5.setCellValue(record.getR13_call().doubleValue());
//    R13cell5.setCellStyle(numberStyle);
//} else {
//    R13cell5.setCellValue("");
//    R13cell5.setCellStyle(textStyle);
//}
//
//// R13 Col G
//Cell R13cell6 = row.createCell(6);
//if (record.getR13_savings() != null) {
//    R13cell6.setCellValue(record.getR13_savings().doubleValue());
//    R13cell6.setCellStyle(numberStyle);
//} else {
//    R13cell6.setCellValue("");
//    R13cell6.setCellStyle(textStyle);
//	
//}
//
//// R13 Col H
//Cell R13cell7 = row.createCell(7);
//if (record.getR13_notice_0to31()!= null) {
//    R13cell7.setCellValue(record.getR13_notice_0to31().doubleValue());
//    R13cell7.setCellStyle(numberStyle);
//} else {
//    R13cell7.setCellValue("");
//    R13cell7.setCellStyle(textStyle);
//	
//}
//
//// R13 Col I
//Cell R13cell8= row.createCell(8);
//if (record.getR13_notice_32to88() != null) {
//    R13cell8.setCellValue(record.getR13_notice_32to88().doubleValue());
//    R13cell8.setCellStyle(numberStyle);
//} else {
//    R13cell8.setCellValue("");
//    R13cell8.setCellStyle(textStyle);
//}
//
//// R13 Col J
//Cell R13cell9 = row.createCell(9);
//if (record.getR13_fix_depo_91_day_depo() != null) {
//    R13cell9.setCellValue(record.getR13_fix_depo_91_day_depo().doubleValue());
//    R13cell9.setCellStyle(numberStyle);
//} else {
//    R13cell9.setCellValue("");
//    R13cell9.setCellStyle(textStyle);
//}
//
//// R13 Col K
//Cell R13cell10 = row.createCell(10);
//if (record.getR13_fix_depo_1to2() != null) {
//    R13cell10.setCellValue(record.getR13_fix_depo_1to2().doubleValue());
//    R13cell10.setCellStyle(numberStyle);
//} else {
//    R13cell10.setCellValue("");
//    R13cell10.setCellStyle(textStyle);
//}
//
//// R13 Col L
//Cell R13cell11 = row.createCell(11);
//if (record.getR13_fix_depo_4to6() != null) {
//    R13cell11.setCellValue(record.getR13_fix_depo_4to6().doubleValue());
//    R13cell11.setCellStyle(numberStyle);
//} else {
//    R13cell11.setCellValue("");
//    R13cell11.setCellStyle(textStyle);
//}
//
//// R13 Col M
//Cell R13cell12 = row.createCell(12);
//if (record.getR13_fix_depo_7to12() != null) {
//    R13cell12.setCellValue(record.getR13_fix_depo_7to12().doubleValue());
//    R13cell12.setCellStyle(numberStyle);
//} else {
//    R13cell12.setCellValue("");
//    R13cell12.setCellStyle(textStyle);
//}
//
//// R13 Col N
//Cell R13cell13 = row.createCell(13);
//if (record.getR13_fix_depo_13to18()!= null) {
//    R13cell13.setCellValue(record.getR13_fix_depo_13to18().doubleValue());
//    R13cell13.setCellStyle(numberStyle);
//} else {
//    R13cell13.setCellValue("");
//    R13cell13.setCellStyle(textStyle);
//}
//
//// R13 Col O
//Cell R13cell14 = row.createCell(14);
//if (record.getR13_fix_depo_19to24()!= null) {
//    R13cell14.setCellValue(record.getR13_fix_depo_19to24().doubleValue());
//    R13cell14.setCellStyle(numberStyle);
//} else {
//    R13cell14.setCellValue("");
//    R13cell14.setCellStyle(textStyle);
//}
//
//// R13 Col P
//Cell R13cell15 = row.createCell(15);
//if (record.getR13_fix_depo_over24() != null) {
//    R13cell15.setCellValue(record.getR13_fix_depo_over24().doubleValue());
//    R13cell15.setCellStyle(numberStyle);
//} else {
//    R13cell15.setCellValue("");
//    R13cell15.setCellStyle(textStyle);
//}
//
//
//// R13 Col Q
//Cell R13cell16 = row.createCell(16);
//if (record.getR13_cer_of_depo() != null) {
//    R13cell16.setCellValue(record.getR13_cer_of_depo().doubleValue());
//    R13cell16.setCellStyle(numberStyle);
//} else {
//    R13cell16.setCellValue("");
//    R13cell16.setCellStyle(textStyle);
//}
//
//// R13 Col S
//Cell R13cell18 = row.createCell(18);
//if (record.getR13_pula_equivalent() != null) {
//    R13cell18.setCellValue(record.getR13_pula_equivalent().doubleValue());
//    R13cell18.setCellStyle(numberStyle);
//} else {
//    R13cell18.setCellValue("");
//    R13cell18.setCellStyle(textStyle);
//}
// 
//
//// R13 Col T
//Cell R13cell19 = row.createCell(19);
//if (record.getR13_avg_pula_equivalent() != null) {
//    R13cell19.setCellValue(record.getR13_avg_pula_equivalent().doubleValue());
//    R13cell19.setCellStyle(numberStyle);
//} else {
//    R13cell19.setCellValue("");
//    R13cell19.setCellStyle(textStyle);
//}
//
//// R14 Col B
//row = sheet.getRow(13);
//Cell R14cell1 = row.createCell(1);
//if (record.getR14_ex_rate_buy() != null) {
//    R14cell1.setCellValue(record.getR14_ex_rate_buy().doubleValue());
//    R14cell1.setCellStyle(numberStyle);
//} else {
//    R14cell1.setCellValue("");
//    R14cell1.setCellStyle(textStyle);
//}
//
//// R14 Col C
//Cell R14cell2 = row.createCell(2);
//if (record.getR14_ex_rate_mid() != null) {
//    R14cell2.setCellValue(record.getR14_ex_rate_mid().doubleValue());
//    R14cell2.setCellStyle(numberStyle);
//} else {
//    R14cell2.setCellValue("");
//    R14cell2.setCellStyle(textStyle);
//}
//
//// R14 Col D
//Cell R14cell3 = row.createCell(3);
//if (record.getR14_ex_rate_sell() != null) {
//    R14cell3.setCellValue(record.getR14_ex_rate_sell().doubleValue());
//    R14cell3.setCellStyle(numberStyle);
//} else {
//    R14cell3.setCellValue("");
//    R14cell3.setCellStyle(textStyle);
//}
//
//// R14 Col E
//Cell R14cell4 = row.createCell(4);
//if (record.getR14_current() != null) {
//    R14cell4.setCellValue(record.getR14_current().doubleValue());
//    R14cell4.setCellStyle(numberStyle);
//} else {
//    R14cell4.setCellValue("");
//    R14cell1.setCellStyle(textStyle);
//}
//
//// R14 Col F
//Cell R14cell5 = row.createCell(5);
//if (record.getR14_call() != null) {
//    R14cell5.setCellValue(record.getR14_call().doubleValue());
//    R14cell5.setCellStyle(numberStyle);
//} else {
//    R14cell5.setCellValue("");
//    R14cell5.setCellStyle(textStyle);
//}
//
//// R14 Col G
//Cell R14cell6 = row.createCell(6);
//if (record.getR14_savings() != null) {
//    R14cell6.setCellValue(record.getR14_savings().doubleValue());
//    R14cell6.setCellStyle(numberStyle);
//} else {
//    R14cell6.setCellValue("");
//    R14cell6.setCellStyle(textStyle);
//	
//}
//
//// R14 Col H
//Cell R14cell7 = row.createCell(7);
//if (record.getR14_notice_0to31()!= null) {
//    R14cell7.setCellValue(record.getR14_notice_0to31().doubleValue());
//    R14cell7.setCellStyle(numberStyle);
//} else {
//    R14cell7.setCellValue("");
//    R14cell7.setCellStyle(textStyle);
//	
//}
//
//// R14 Col I
//Cell R14cell8= row.createCell(8);
//if (record.getR14_notice_32to88() != null) {
//    R14cell8.setCellValue(record.getR14_notice_32to88().doubleValue());
//    R14cell8.setCellStyle(numberStyle);
//} else {
//    R14cell8.setCellValue("");
//    R14cell8.setCellStyle(textStyle);
//}
//
//// R14 Col J
//Cell R14cell9 = row.createCell(9);
//if (record.getR14_fix_depo_91_day_depo() != null) {
//    R14cell9.setCellValue(record.getR14_fix_depo_91_day_depo().doubleValue());
//    R14cell9.setCellStyle(numberStyle);
//} else {
//    R14cell9.setCellValue("");
//    R14cell9.setCellStyle(textStyle);
//}
//
//// R14 Col K
//Cell R14cell10 = row.createCell(10);
//if (record.getR14_fix_depo_1to2() != null) {
//    R14cell10.setCellValue(record.getR14_fix_depo_1to2().doubleValue());
//    R14cell10.setCellStyle(numberStyle);
//} else {
//    R14cell10.setCellValue("");
//    R14cell10.setCellStyle(textStyle);
//}
//
//// R14 Col L
//Cell R14cell11 = row.createCell(11);
//if (record.getR14_fix_depo_4to6() != null) {
//    R14cell11.setCellValue(record.getR14_fix_depo_4to6().doubleValue());
//    R14cell11.setCellStyle(numberStyle);
//} else {
//    R14cell11.setCellValue("");
//    R14cell11.setCellStyle(textStyle);
//}
//
//// R14 Col M
//Cell R14cell12 = row.createCell(12);
//if (record.getR14_fix_depo_7to12() != null) {
//    R14cell12.setCellValue(record.getR14_fix_depo_7to12().doubleValue());
//    R14cell12.setCellStyle(numberStyle);
//} else {
//    R14cell12.setCellValue("");
//    R14cell12.setCellStyle(textStyle);
//}
//
//// R14 Col N
//Cell R14cell13 = row.createCell(13);
//if (record.getR14_fix_depo_13to18()!= null) {
//    R14cell13.setCellValue(record.getR14_fix_depo_13to18().doubleValue());
//    R14cell13.setCellStyle(numberStyle);
//} else {
//    R14cell13.setCellValue("");
//    R14cell13.setCellStyle(textStyle);
//}
//
//// R14 Col O
//Cell R14cell14 = row.createCell(14);
//if (record.getR14_fix_depo_19to24()!= null) {
//    R14cell14.setCellValue(record.getR14_fix_depo_19to24().doubleValue());
//    R14cell14.setCellStyle(numberStyle);
//} else {
//    R14cell14.setCellValue("");
//    R14cell14.setCellStyle(textStyle);
//}
//
//// R14 Col P
//Cell R14cell15 = row.createCell(15);
//if (record.getR14_fix_depo_over24() != null) {
//    R14cell15.setCellValue(record.getR14_fix_depo_over24().doubleValue());
//    R14cell15.setCellStyle(numberStyle);
//} else {
//    R14cell15.setCellValue("");
//    R14cell15.setCellStyle(textStyle);
//}
//
//
//// R14 Col Q
//Cell R14cell16 = row.createCell(16);
//if (record.getR14_cer_of_depo() != null) {
//    R14cell16.setCellValue(record.getR14_cer_of_depo().doubleValue());
//    R14cell16.setCellStyle(numberStyle);
//} else {
//    R14cell16.setCellValue("");
//    R14cell16.setCellStyle(textStyle);
//}
//
//// R14 Col S
//Cell R14cell18 = row.createCell(18);
//if (record.getR14_pula_equivalent() != null) {
//    R14cell18.setCellValue(record.getR14_pula_equivalent().doubleValue());
//    R14cell18.setCellStyle(numberStyle);
//} else {
//    R14cell18.setCellValue("");
//    R14cell18.setCellStyle(textStyle);
//}
// 
//
//// R14 Col T
//Cell R14cell19 = row.createCell(19);
//if (record.getR14_avg_pula_equivalent() != null) {
//    R14cell19.setCellValue(record.getR14_avg_pula_equivalent().doubleValue());
//    R14cell19.setCellStyle(numberStyle);
//} else {
//    R14cell19.setCellValue("");
//    R14cell19.setCellStyle(textStyle);
//}
//
//// R15 Col B
//row = sheet.getRow(14);
//Cell R15cell1 = row.createCell(1);
//if (record.getR15_ex_rate_buy() != null) {
//    R15cell1.setCellValue(record.getR15_ex_rate_buy().doubleValue());
//    R15cell1.setCellStyle(numberStyle);
//} else {
//    R15cell1.setCellValue("");
//    R15cell1.setCellStyle(textStyle);
//}
//
//// R15 Col C
//Cell R15cell2 = row.createCell(2);
//if (record.getR15_ex_rate_mid() != null) {
//    R15cell2.setCellValue(record.getR15_ex_rate_mid().doubleValue());
//    R15cell2.setCellStyle(numberStyle);
//} else {
//    R15cell2.setCellValue("");
//    R15cell2.setCellStyle(textStyle);
//}
//
//// R15 Col D
//Cell R15cell3 = row.createCell(3);
//if (record.getR15_ex_rate_sell() != null) {
//    R15cell3.setCellValue(record.getR15_ex_rate_sell().doubleValue());
//    R15cell3.setCellStyle(numberStyle);
//} else {
//    R15cell3.setCellValue("");
//    R15cell3.setCellStyle(textStyle);
//}
//
//// R15 Col E
//Cell R15cell4 = row.createCell(4);
//if (record.getR15_current() != null) {
//    R15cell4.setCellValue(record.getR15_current().doubleValue());
//    R15cell4.setCellStyle(numberStyle);
//} else {
//    R15cell4.setCellValue("");
//    R15cell1.setCellStyle(textStyle);
//}
//
//// R15 Col F
//Cell R15cell5 = row.createCell(5);
//if (record.getR15_call() != null) {
//    R15cell5.setCellValue(record.getR15_call().doubleValue());
//    R15cell5.setCellStyle(numberStyle);
//} else {
//    R15cell5.setCellValue("");
//    R15cell5.setCellStyle(textStyle);
//}
//
//// R15 Col G
//Cell R15cell6 = row.createCell(6);
//if (record.getR15_savings() != null) {
//    R15cell6.setCellValue(record.getR15_savings().doubleValue());
//    R15cell6.setCellStyle(numberStyle);
//} else {
//    R15cell6.setCellValue("");
//    R15cell6.setCellStyle(textStyle);
//	
//}
//
//// R15 Col H
//Cell R15cell7 = row.createCell(7);
//if (record.getR15_notice_0to31()!= null) {
//    R15cell7.setCellValue(record.getR15_notice_0to31().doubleValue());
//    R15cell7.setCellStyle(numberStyle);
//} else {
//    R15cell7.setCellValue("");
//    R15cell7.setCellStyle(textStyle);
//	
//}
//
//// R15 Col I
//Cell R15cell8= row.createCell(8);
//if (record.getR15_notice_32to88() != null) {
//    R15cell8.setCellValue(record.getR15_notice_32to88().doubleValue());
//    R15cell8.setCellStyle(numberStyle);
//} else {
//    R15cell8.setCellValue("");
//    R15cell8.setCellStyle(textStyle);
//}
//
//// R15 Col J
//Cell R15cell9 = row.createCell(9);
//if (record.getR15_fix_depo_91_day_depo() != null) {
//    R15cell9.setCellValue(record.getR15_fix_depo_91_day_depo().doubleValue());
//    R15cell9.setCellStyle(numberStyle);
//} else {
//    R15cell9.setCellValue("");
//    R15cell9.setCellStyle(textStyle);
//}
//
//// R15 Col K
//Cell R15cell10 = row.createCell(10);
//if (record.getR15_fix_depo_1to2() != null) {
//    R15cell10.setCellValue(record.getR15_fix_depo_1to2().doubleValue());
//    R15cell10.setCellStyle(numberStyle);
//} else {
//    R15cell10.setCellValue("");
//    R15cell10.setCellStyle(textStyle);
//}
//
//// R15 Col L
//Cell R15cell11 = row.createCell(11);
//if (record.getR15_fix_depo_4to6() != null) {
//    R15cell11.setCellValue(record.getR15_fix_depo_4to6().doubleValue());
//    R15cell11.setCellStyle(numberStyle);
//} else {
//    R15cell11.setCellValue("");
//    R15cell11.setCellStyle(textStyle);
//}
//
//// R15 Col M
//Cell R15cell12 = row.createCell(12);
//if (record.getR15_fix_depo_7to12() != null) {
//    R15cell12.setCellValue(record.getR15_fix_depo_7to12().doubleValue());
//    R15cell12.setCellStyle(numberStyle);
//} else {
//    R15cell12.setCellValue("");
//    R15cell12.setCellStyle(textStyle);
//}
//
//// R15 Col N
//Cell R15cell13 = row.createCell(13);
//if (record.getR15_fix_depo_13to18()!= null) {
//    R15cell13.setCellValue(record.getR15_fix_depo_13to18().doubleValue());
//    R15cell13.setCellStyle(numberStyle);
//} else {
//    R15cell13.setCellValue("");
//    R15cell13.setCellStyle(textStyle);
//}
//
//// R15 Col O
//Cell R15cell14 = row.createCell(14);
//if (record.getR15_fix_depo_19to24()!= null) {
//    R15cell14.setCellValue(record.getR15_fix_depo_19to24().doubleValue());
//    R15cell14.setCellStyle(numberStyle);
//} else {
//    R15cell14.setCellValue("");
//    R15cell14.setCellStyle(textStyle);
//}
//
//// R15 Col P
//Cell R15cell15 = row.createCell(15);
//if (record.getR15_fix_depo_over24() != null) {
//    R15cell15.setCellValue(record.getR15_fix_depo_over24().doubleValue());
//    R15cell15.setCellStyle(numberStyle);
//} else {
//    R15cell15.setCellValue("");
//    R15cell15.setCellStyle(textStyle);
//}
//
//
//// R15 Col Q
//Cell R15cell16 = row.createCell(16);
//if (record.getR15_cer_of_depo() != null) {
//    R15cell16.setCellValue(record.getR15_cer_of_depo().doubleValue());
//    R15cell16.setCellStyle(numberStyle);
//} else {
//    R15cell16.setCellValue("");
//    R15cell16.setCellStyle(textStyle);
//}
//
//// R15 Col S
//Cell R15cell18 = row.createCell(18);
//if (record.getR15_pula_equivalent() != null) {
//    R15cell18.setCellValue(record.getR15_pula_equivalent().doubleValue());
//    R15cell18.setCellStyle(numberStyle);
//} else {
//    R15cell18.setCellValue("");
//    R15cell18.setCellStyle(textStyle);
//}
// 
//
//// R15 Col T
//Cell R15cell19 = row.createCell(19);
//if (record.getR15_avg_pula_equivalent() != null) {
//    R15cell19.setCellValue(record.getR15_avg_pula_equivalent().doubleValue());
//    R15cell19.setCellStyle(numberStyle);
//} else {
//    R15cell19.setCellValue("");
//    R15cell19.setCellStyle(textStyle);
//}
//
//// R16 Col B
//row = sheet.getRow(15);
//Cell R16cell1 = row.createCell(1);
//if (record.getR16_ex_rate_buy() != null) {
//    R16cell1.setCellValue(record.getR16_ex_rate_buy().doubleValue());
//    R16cell1.setCellStyle(numberStyle);
//} else {
//    R16cell1.setCellValue("");
//    R16cell1.setCellStyle(textStyle);
//}
//
//// R16 Col C
//Cell R16cell2 = row.createCell(2);
//if (record.getR16_ex_rate_mid() != null) {
//    R16cell2.setCellValue(record.getR16_ex_rate_mid().doubleValue());
//    R16cell2.setCellStyle(numberStyle);
//} else {
//    R16cell2.setCellValue("");
//    R16cell2.setCellStyle(textStyle);
//}
//
//// R16 Col D
//Cell R16cell3 = row.createCell(3);
//if (record.getR16_ex_rate_sell() != null) {
//    R16cell3.setCellValue(record.getR16_ex_rate_sell().doubleValue());
//    R16cell3.setCellStyle(numberStyle);
//} else {
//    R16cell3.setCellValue("");
//    R16cell3.setCellStyle(textStyle);
//}
//
//// R16 Col E
//Cell R16cell4 = row.createCell(4);
//if (record.getR16_current() != null) {
//    R16cell4.setCellValue(record.getR16_current().doubleValue());
//    R16cell4.setCellStyle(numberStyle);
//} else {
//    R16cell4.setCellValue("");
//    R16cell1.setCellStyle(textStyle);
//}
//
//// R16 Col F
//Cell R16cell5 = row.createCell(5);
//if (record.getR16_call() != null) {
//    R16cell5.setCellValue(record.getR16_call().doubleValue());
//    R16cell5.setCellStyle(numberStyle);
//} else {
//    R16cell5.setCellValue("");
//    R16cell5.setCellStyle(textStyle);
//}
//
//// R16 Col G
//Cell R16cell6 = row.createCell(6);
//if (record.getR16_savings() != null) {
//    R16cell6.setCellValue(record.getR16_savings().doubleValue());
//    R16cell6.setCellStyle(numberStyle);
//} else {
//    R16cell6.setCellValue("");
//    R16cell6.setCellStyle(textStyle);
//	
//}
//
//// R16 Col H
//Cell R16cell7 = row.createCell(7);
//if (record.getR16_notice_0to31()!= null) {
//    R16cell7.setCellValue(record.getR16_notice_0to31().doubleValue());
//    R16cell7.setCellStyle(numberStyle);
//} else {
//    R16cell7.setCellValue("");
//    R16cell7.setCellStyle(textStyle);
//	
//}
//
//// R16 Col I
//Cell R16cell8= row.createCell(8);
//if (record.getR16_notice_32to88() != null) {
//    R16cell8.setCellValue(record.getR16_notice_32to88().doubleValue());
//    R16cell8.setCellStyle(numberStyle);
//} else {
//    R16cell8.setCellValue("");
//    R16cell8.setCellStyle(textStyle);
//}
//
//// R16 Col J
//Cell R16cell9 = row.createCell(9);
//if (record.getR16_fix_depo_91_day_depo() != null) {
//    R16cell9.setCellValue(record.getR16_fix_depo_91_day_depo().doubleValue());
//    R16cell9.setCellStyle(numberStyle);
//} else {
//    R16cell9.setCellValue("");
//    R16cell9.setCellStyle(textStyle);
//}
//
//// R16 Col K
//Cell R16cell10 = row.createCell(10);
//if (record.getR16_fix_depo_1to2() != null) {
//    R16cell10.setCellValue(record.getR16_fix_depo_1to2().doubleValue());
//    R16cell10.setCellStyle(numberStyle);
//} else {
//    R16cell10.setCellValue("");
//    R16cell10.setCellStyle(textStyle);
//}
//
//// R16 Col L
//Cell R16cell11 = row.createCell(11);
//if (record.getR16_fix_depo_4to6() != null) {
//    R16cell11.setCellValue(record.getR16_fix_depo_4to6().doubleValue());
//    R16cell11.setCellStyle(numberStyle);
//} else {
//    R16cell11.setCellValue("");
//    R16cell11.setCellStyle(textStyle);
//}
//
//// R16 Col M
//Cell R16cell12 = row.createCell(12);
//if (record.getR16_fix_depo_7to12() != null) {
//    R16cell12.setCellValue(record.getR16_fix_depo_7to12().doubleValue());
//    R16cell12.setCellStyle(numberStyle);
//} else {
//    R16cell12.setCellValue("");
//    R16cell12.setCellStyle(textStyle);
//}
//
//// R16 Col N
//Cell R16cell13 = row.createCell(13);
//if (record.getR16_fix_depo_13to18()!= null) {
//    R16cell13.setCellValue(record.getR16_fix_depo_13to18().doubleValue());
//    R16cell13.setCellStyle(numberStyle);
//} else {
//    R16cell13.setCellValue("");
//    R16cell13.setCellStyle(textStyle);
//}
//
//// R16 Col O
//Cell R16cell14 = row.createCell(14);
//if (record.getR16_fix_depo_19to24()!= null) {
//    R16cell14.setCellValue(record.getR16_fix_depo_19to24().doubleValue());
//    R16cell14.setCellStyle(numberStyle);
//} else {
//    R16cell14.setCellValue("");
//    R16cell14.setCellStyle(textStyle);
//}
//
//// R16 Col P
//Cell R16cell15 = row.createCell(15);
//if (record.getR16_fix_depo_over24() != null) {
//    R16cell15.setCellValue(record.getR16_fix_depo_over24().doubleValue());
//    R16cell15.setCellStyle(numberStyle);
//} else {
//    R16cell15.setCellValue("");
//    R16cell15.setCellStyle(textStyle);
//
//}
//
//// R16 Col Q
//Cell R16cell16 = row.createCell(16);
//if (record.getR16_cer_of_depo() != null) {
//    R16cell16.setCellValue(record.getR16_cer_of_depo().doubleValue());
//    R16cell16.setCellStyle(numberStyle);
//} else {
//    R16cell16.setCellValue("");
//    R16cell16.setCellStyle(textStyle);
//}
//
//// R16 Col S
//Cell R16cell18 = row.createCell(18);
//if (record.getR16_pula_equivalent() != null) {
//    R16cell18.setCellValue(record.getR16_pula_equivalent().doubleValue());
//    R16cell18.setCellStyle(numberStyle);
//} else {
//    R16cell18.setCellValue("");
//    R16cell18.setCellStyle(textStyle);
//}
// 
//
//// R16 Col T
//Cell R16cell19 = row.createCell(19);
//if (record.getR16_avg_pula_equivalent() != null) {
//    R16cell19.setCellValue(record.getR16_avg_pula_equivalent().doubleValue());
//    R16cell19.setCellStyle(numberStyle);
//} else {
//    R16cell19.setCellValue("");
//    R16cell19.setCellStyle(textStyle);
//}
//
//// R17 Col B
//row = sheet.getRow(16);
//Cell R17cell1 = row.createCell(1);
//if (record.getR17_ex_rate_buy() != null) {
//    R17cell1.setCellValue(record.getR17_ex_rate_buy().doubleValue());
//    R17cell1.setCellStyle(numberStyle);
//} else {
//    R17cell1.setCellValue("");
//    R17cell1.setCellStyle(textStyle);
//}
//
//// R17 Col C
//Cell R17cell2 = row.createCell(2);
//if (record.getR17_ex_rate_mid() != null) {
//    R17cell2.setCellValue(record.getR17_ex_rate_mid().doubleValue());
//    R17cell2.setCellStyle(numberStyle);
//} else {
//    R17cell2.setCellValue("");
//    R17cell2.setCellStyle(textStyle);
//}
//
//// R17 Col D
//Cell R17cell3 = row.createCell(3);
//if (record.getR17_ex_rate_sell() != null) {
//    R17cell3.setCellValue(record.getR17_ex_rate_sell().doubleValue());
//    R17cell3.setCellStyle(numberStyle);
//} else {
//    R17cell3.setCellValue("");
//    R17cell3.setCellStyle(textStyle);
//}
//
//// R18 Col B
//row = sheet.getRow(17);
//Cell R18cell1 = row.createCell(1);
//if (record.getR18_ex_rate_buy() != null) {
//    R18cell1.setCellValue(record.getR18_ex_rate_buy().doubleValue());
//    R18cell1.setCellStyle(numberStyle);
//} else {
//    R18cell1.setCellValue("");
//    R18cell1.setCellStyle(textStyle);
//}
//
//// R18 Col C
//Cell R18cell2 = row.createCell(2);
//if (record.getR18_ex_rate_mid() != null) {
//    R18cell2.setCellValue(record.getR18_ex_rate_mid().doubleValue());
//    R18cell2.setCellStyle(numberStyle);
//} else {
//    R18cell2.setCellValue("");
//    R18cell2.setCellStyle(textStyle);
//}
//
//// R18 Col D
//Cell R18cell3 = row.createCell(3);
//if (record.getR18_ex_rate_sell() != null) {
//    R18cell3.setCellValue(record.getR18_ex_rate_sell().doubleValue());
//    R18cell3.setCellStyle(numberStyle);
//} else {
//    R18cell3.setCellValue("");
//    R18cell3.setCellStyle(textStyle);
//}
//
//// R18 Col E
//Cell R18cell4 = row.createCell(4);
//if (record.getR18_current() != null) {
//    R18cell4.setCellValue(record.getR18_current().doubleValue());
//    R18cell4.setCellStyle(numberStyle);
//} else {
//    R18cell4.setCellValue("");
//    R18cell1.setCellStyle(textStyle);
//}
//
//// R18 Col F
//Cell R18cell5 = row.createCell(5);
//if (record.getR18_call() != null) {
//    R18cell5.setCellValue(record.getR18_call().doubleValue());
//    R18cell5.setCellStyle(numberStyle);
//} else {
//    R18cell5.setCellValue("");
//    R18cell5.setCellStyle(textStyle);
//}
//
//// R18 Col G
//Cell R18cell6 = row.createCell(6);
//if (record.getR18_savings() != null) {
//    R18cell6.setCellValue(record.getR18_savings().doubleValue());
//    R18cell6.setCellStyle(numberStyle);
//} else {
//    R18cell6.setCellValue("");
//    R18cell6.setCellStyle(textStyle);
//	
//}
//
//// R18 Col H
//Cell R18cell7 = row.createCell(7);
//if (record.getR18_notice_0to31()!= null) {
//    R18cell7.setCellValue(record.getR18_notice_0to31().doubleValue());
//    R18cell7.setCellStyle(numberStyle);
//} else {
//    R18cell7.setCellValue("");
//    R18cell7.setCellStyle(textStyle);
//	
//}
//
//// R18 Col I
//Cell R18cell8= row.createCell(8);
//if (record.getR18_notice_32to88() != null) {
//    R18cell8.setCellValue(record.getR18_notice_32to88().doubleValue());
//    R18cell8.setCellStyle(numberStyle);
//} else {
//    R18cell8.setCellValue("");
//    R18cell8.setCellStyle(textStyle);
//}
//
//// R18 Col J
//Cell R18cell9 = row.createCell(9);
//if (record.getR18_fix_depo_91_day_depo() != null) {
//    R18cell9.setCellValue(record.getR18_fix_depo_91_day_depo().doubleValue());
//    R18cell9.setCellStyle(numberStyle);
//} else {
//    R18cell9.setCellValue("");
//    R18cell9.setCellStyle(textStyle);
//}
//
//// R18 Col K
//Cell R18cell10 = row.createCell(10);
//if (record.getR18_fix_depo_1to2() != null) {
//    R18cell10.setCellValue(record.getR18_fix_depo_1to2().doubleValue());
//    R18cell10.setCellStyle(numberStyle);
//} else {
//    R18cell10.setCellValue("");
//    R18cell10.setCellStyle(textStyle);
//}
//
//// R18 Col L
//Cell R18cell11 = row.createCell(11);
//if (record.getR18_fix_depo_4to6() != null) {
//    R18cell11.setCellValue(record.getR18_fix_depo_4to6().doubleValue());
//    R18cell11.setCellStyle(numberStyle);
//} else {
//    R18cell11.setCellValue("");
//    R18cell11.setCellStyle(textStyle);
//}
//
//// R18 Col M
//Cell R18cell12 = row.createCell(12);
//if (record.getR18_fix_depo_7to12() != null) {
//    R18cell12.setCellValue(record.getR18_fix_depo_7to12().doubleValue());
//    R18cell12.setCellStyle(numberStyle);
//} else {
//    R18cell12.setCellValue("");
//    R18cell12.setCellStyle(textStyle);
//}
//
//// R18 Col N
//Cell R18cell13 = row.createCell(13);
//if (record.getR18_fix_depo_13to18()!= null) {
//    R18cell13.setCellValue(record.getR18_fix_depo_13to18().doubleValue());
//    R18cell13.setCellStyle(numberStyle);
//} else {
//    R18cell13.setCellValue("");
//    R18cell13.setCellStyle(textStyle);
//}
//
//// R18 Col O
//Cell R18cell14 = row.createCell(14);
//if (record.getR18_fix_depo_19to24()!= null) {
//    R18cell14.setCellValue(record.getR18_fix_depo_19to24().doubleValue());
//    R18cell14.setCellStyle(numberStyle);
//} else {
//    R18cell14.setCellValue("");
//    R18cell14.setCellStyle(textStyle);
//}
//
//// R18 Col P
//Cell R18cell15 = row.createCell(15);
//if (record.getR18_fix_depo_over24() != null) {
//    R18cell15.setCellValue(record.getR18_fix_depo_over24().doubleValue());
//    R18cell15.setCellStyle(numberStyle);
//} else {
//    R18cell15.setCellValue("");
//    R18cell15.setCellStyle(textStyle);
//}
//
//
//// R18 Col Q
//Cell R18cell16 = row.createCell(16);
//if (record.getR18_cer_of_depo() != null) {
//    R18cell16.setCellValue(record.getR18_cer_of_depo().doubleValue());
//    R18cell16.setCellStyle(numberStyle);
//} else {
//    R18cell16.setCellValue("");
//    R18cell16.setCellStyle(textStyle);
//}
//// R18 Col R
//Cell R18cell17 = row.createCell(17);
//if (record.getR18_total() != null) {
//    R18cell17.setCellValue(record.getR18_total().doubleValue());
//    R18cell17.setCellStyle(numberStyle);
//} else {
//    R18cell17.setCellValue("");
//    R18cell17.setCellStyle(textStyle);
//}
//// R18 Col S
//Cell R18cell18 = row.createCell(18);
//if (record.getR18_pula_equivalent() != null) {
//    R18cell18.setCellValue(record.getR18_pula_equivalent().doubleValue());
//    R18cell18.setCellStyle(numberStyle);
//} else {
//    R18cell18.setCellValue("");
//    R18cell18.setCellStyle(textStyle);
//}
//// R18 Col S
//Cell R18cell19 = row.createCell(19);
//if (record.getR18_avg_pula_equivalent() != null) {
//    R18cell19.setCellValue(record.getR18_avg_pula_equivalent().doubleValue());
//    R18cell18.setCellStyle(numberStyle);
//} else {
//    R18cell19.setCellValue("");
//    R18cell19.setCellStyle(textStyle);
//}
//
////Entity 2
//// R28 Col B
//row = sheet.getRow(27);
//Cell R28cell1 = row.createCell(1);
//if (record.getR28_import() != null) {
//    R28cell1.setCellValue(record.getR28_import().doubleValue());
//    R28cell1.setCellStyle(numberStyle);
//} else {
//    R28cell1.setCellValue("");
//    R28cell1.setCellStyle(textStyle);
//}
//// R28 Col C
//Cell R28cell2 = row.createCell(2);
//if (record.getR28_investment () != null) {
//    R28cell2.setCellValue(record.getR28_investment().doubleValue());
//    R28cell2.setCellStyle(numberStyle);
//} else {
//    R28cell2.setCellValue("");
//    R28cell2.setCellStyle(textStyle);
//}
//// R28 Col D
//Cell R28cell3 = row.createCell(3);
//if (record.getR28_other () != null) {
//    R28cell3.setCellValue(record.getR28_other().doubleValue());
//    R28cell3.setCellStyle(numberStyle);
//} else {
//    R28cell3.setCellValue("");
//    R28cell3.setCellStyle(textStyle);
//}
//// R29 Col B
//row = sheet.getRow(28);
//Cell R29cell1 = row.createCell(1);
//if (record.getR29_import() != null) {
//    R29cell1.setCellValue(record.getR29_import().doubleValue());
//    R29cell1.setCellStyle(numberStyle);
//} else {
//    R29cell1.setCellValue("");
//    R29cell1.setCellStyle(textStyle);
//}
//// R29 Col C
//Cell R29cell2 = row.createCell(2);
//if (record.getR29_investment () != null) {
//    R29cell2.setCellValue(record.getR29_investment().doubleValue());
//    R29cell2.setCellStyle(numberStyle);
//} else {
//    R29cell2.setCellValue("");
//    R29cell2.setCellStyle(textStyle);
//}
//// R29 Col D
//Cell R29cell3 = row.createCell(3);
//if (record.getR29_other () != null) {
//    R29cell3.setCellValue(record.getR29_other().doubleValue());
//    R29cell3.setCellStyle(numberStyle);
//} else {
//    R29cell3.setCellValue("");
//    R29cell3.setCellStyle(textStyle);
//}
//
//// R30 Col B
//row = sheet.getRow(29);
//Cell R30cell1 = row.createCell(1);
//if (record.getR30_import() != null) {
//    R30cell1.setCellValue(record.getR30_import().doubleValue());
//    R30cell1.setCellStyle(numberStyle);
//} else {
//    R30cell1.setCellValue("");
//    R30cell1.setCellStyle(textStyle);
//}
//// R30 Col C
//Cell R30cell2 = row.createCell(2);
//if (record.getR30_investment () != null) {
//    R30cell2.setCellValue(record.getR30_investment().doubleValue());
//    R30cell2.setCellStyle(numberStyle);
//} else {
//    R30cell2.setCellValue("");
//    R30cell2.setCellStyle(textStyle);
//}
//// R30 Col D
//Cell R30cell3 = row.createCell(3);
//if (record.getR30_other () != null) {
//    R30cell3.setCellValue(record.getR30_other().doubleValue());
//    R30cell3.setCellStyle(numberStyle);
//} else {
//    R30cell3.setCellValue("");
//    R30cell3.setCellStyle(textStyle);
//}
//// R31 Col B
//row = sheet.getRow(30);
//Cell R31cell1 = row.createCell(1);
//if (record.getR31_import() != null) {
//    R31cell1.setCellValue(record.getR31_import().doubleValue());
//    R31cell1.setCellStyle(numberStyle);
//} else {
//    R31cell1.setCellValue("");
//    R31cell1.setCellStyle(textStyle);
//}
//// R31 Col C
//Cell R31cell2 = row.createCell(2);
//if (record.getR31_investment () != null) {
//    R31cell2.setCellValue(record.getR31_investment().doubleValue());
//    R31cell2.setCellStyle(numberStyle);
//} else {
//    R31cell2.setCellValue("");
//    R31cell2.setCellStyle(textStyle);
//}
//// R31 Col D
//Cell R31cell3 = row.createCell(3);
//if (record.getR31_other () != null) {
//    R31cell3.setCellValue(record.getR31_other().doubleValue());
//    R31cell3.setCellStyle(numberStyle);
//} else {
//    R31cell3.setCellValue("");
//    R31cell3.setCellStyle(textStyle);
//}
//// R32 Col B
//row = sheet.getRow(31);
//Cell R32cell1 = row.createCell(1);
//if (record.getR32_import() != null) {
//    R32cell1.setCellValue(record.getR32_import().doubleValue());
//    R32cell1.setCellStyle(numberStyle);
//} else {
//    R32cell1.setCellValue("");
//    R32cell1.setCellStyle(textStyle);
//}
//// R32 Col C
//Cell R32cell2 = row.createCell(2);
//if (record.getR32_investment () != null) {
//    R32cell2.setCellValue(record.getR32_investment().doubleValue());
//    R32cell2.setCellStyle(numberStyle);
//} else {
//    R32cell2.setCellValue("");
//    R32cell2.setCellStyle(textStyle);
//}
//// R32 Col D
//Cell R32cell3 = row.createCell(3);
//if (record.getR32_other () != null) {
//    R32cell3.setCellValue(record.getR32_other().doubleValue());
//    R32cell3.setCellStyle(numberStyle);
//} else {
//    R32cell3.setCellValue("");
//    R32cell3.setCellStyle(textStyle);
//}
//// R33 Col B
//row = sheet.getRow(32);
//Cell R33cell1 = row.createCell(1);
//if (record.getR33_import() != null) {
//    R33cell1.setCellValue(record.getR33_import().doubleValue());
//    R33cell1.setCellStyle(numberStyle);
//} else {
//    R33cell1.setCellValue("");
//    R33cell1.setCellStyle(textStyle);
//}
//// R33 Col C
//Cell R33cell2 = row.createCell(2);
//if (record.getR33_investment () != null) {
//    R33cell2.setCellValue(record.getR33_investment().doubleValue());
//    R33cell2.setCellStyle(numberStyle);
//} else {
//    R33cell2.setCellValue("");
//    R33cell2.setCellStyle(textStyle);
//}
//// R33 Col D
//Cell R33cell3 = row.createCell(3);
//if (record.getR33_other () != null) {
//    R33cell3.setCellValue(record.getR33_other().doubleValue());
//    R33cell3.setCellStyle(numberStyle);
//} else {
//    R33cell3.setCellValue("");
//    R33cell3.setCellStyle(textStyle);
//}
//
////Entity 3
//
//row = sheet.getRow(27);
//Cell R28cell1e3 = row.createCell(8);
//if (record.getR28_residents () != null) {
//    R28cell1e3.setCellValue(record.getR28_residents().doubleValue());
//    R28cell1e3.setCellStyle(numberStyle);
//} else {
//    R28cell1e3.setCellValue("");
//    R28cell1e3.setCellStyle(textStyle);
//}
//// R28 Col C
//Cell R28cell2e3 = row.createCell(9);
//if (record.getR28_non_residents () != null) {
//    R28cell2e3.setCellValue(record.getR28_non_residents().doubleValue());
//    R28cell2e3.setCellStyle(numberStyle);
//} else {
//    R28cell2e3.setCellValue("");
//    R28cell2e3.setCellStyle(textStyle);
//}
//// R29 Col B
//row = sheet.getRow(28);
//Cell R29cell1e3 = row.createCell(8);
//if (record.getR29_residents () != null) {
//    R29cell1e3.setCellValue(record.getR29_residents().doubleValue());
//    R29cell1e3.setCellStyle(numberStyle);
//} else {
//    R29cell1e3.setCellValue("");
//    R29cell1e3.setCellStyle(textStyle);
//}
//// R29 Col C
//Cell R29cell2e3 = row.createCell(9);
//if (record.getR29_non_residents () != null) {
//    R29cell2e3.setCellValue(record.getR29_non_residents().doubleValue());
//    R29cell2e3.setCellStyle(numberStyle);
//} else {
//    R29cell2e3.setCellValue("");
//    R29cell2e3.setCellStyle(textStyle);
//}
//// R30 Col B
//row = sheet.getRow(29);
//Cell R30cell1e3 = row.createCell(8);
//if (record.getR30_residents () != null) {
//    R30cell1e3.setCellValue(record.getR30_residents().doubleValue());
//    R30cell1e3.setCellStyle(numberStyle);
//} else {
//    R30cell1e3.setCellValue("");
//    R30cell1e3.setCellStyle(textStyle);
//}
//// R30 Col C
//Cell R30cell2e3 = row.createCell(9);
//if (record.getR30_non_residents () != null) {
//    R30cell2e3.setCellValue(record.getR30_non_residents().doubleValue());
//    R30cell2e3.setCellStyle(numberStyle);
//} else {
//    R30cell2e3.setCellValue("");
//    R30cell2e3.setCellStyle(textStyle);
//}
//// R31 Col B
//row = sheet.getRow(30);
//Cell R31cell1e3 = row.createCell(8);
//if (record.getR31_residents () != null) {
//    R31cell1e3.setCellValue(record.getR31_residents().doubleValue());
//    R31cell1e3.setCellStyle(numberStyle);
//} else {
//    R31cell1e3.setCellValue("");
//    R31cell1e3.setCellStyle(textStyle);
//}
//// R31 Col C
//Cell R31cell2e3 = row.createCell(9);
//if (record.getR31_non_residents () != null) {
//    R31cell2e3.setCellValue(record.getR31_non_residents().doubleValue());
//    R31cell2e3.setCellStyle(numberStyle);
//} else {
//    R31cell2e3.setCellValue("");
//    R31cell2e3.setCellStyle(textStyle);
//}
//
//// R32 Col B
//row = sheet.getRow(31);
//Cell R32cell1e3 = row.createCell(8);
//if (record.getR32_residents () != null) {
//    R32cell1e3.setCellValue(record.getR32_residents().doubleValue());
//    R32cell1e3.setCellStyle(numberStyle);
//} else {
//    R32cell1e3.setCellValue("");
//    R32cell1e3.setCellStyle(textStyle);
//}
//// R32 Col C
//Cell R32cell2e3 = row.createCell(9);
//if (record.getR32_non_residents () != null) {
//    R32cell2e3.setCellValue(record.getR32_non_residents().doubleValue());
//    R32cell2e3.setCellStyle(numberStyle);
//} else {
//    R32cell2e3.setCellValue("");
//    R32cell2e3.setCellStyle(textStyle);
//}
//// R33 Col B
//row = sheet.getRow(32);
//Cell R33cell1e3 = row.createCell(8);
//if (record.getR33_residents () != null) {
//    R33cell1e3.setCellValue(record.getR33_residents().doubleValue());
//    R33cell1e3.setCellStyle(numberStyle);
//} else {
//    R33cell1e3.setCellValue("");
//    R33cell1e3.setCellStyle(textStyle);
//}
//// R33 Col C
//Cell R33cell2e3 = row.createCell(9);
//if (record.getR33_non_residents () != null) {
//    R33cell2e3.setCellValue(record.getR33_non_residents().doubleValue());
//    R33cell2e3.setCellStyle(numberStyle);
//} else {
//    R33cell2e3.setCellValue("");
//    R33cell2e3.setCellStyle(textStyle);
//}	
//
//
//
//
//
//				}
//				workbook.setForceFormulaRecalculation(true);
//			} else {
//
//			}
//
//			// Write the final workbook content to the in-memory stream.
//			workbook.write(out);
//
//			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());
//
//			return out.toByteArray();
//		}
//
//	}
//
//	// Resub Email Excel
//	public byte[] BRRS_M_DEP3ResubEmailExcel(String filename, String reportId, String fromdate, String todate,
//			String currency, String dtltype, String type, BigDecimal version) throws Exception {
//
//		logger.info("Service: Starting Archival Email Excel generation process in memory.");
//
//List<M_DEP3_Resub_Summary_Entity> dataList = brrs_M_DEP3_resub_summary_repo
//				.getdatabydateListarchival(dateformat.parse(todate), version);
//		List<M_DEP3_Resub_Archival_Summary_Entity> dataList1 = brrs_M_DEP3_resub_Archival_summary_repo
//				.getdatabydateListarchival(dateformat.parse(todate), version);
//
//		if (dataList.isEmpty()) {
//			logger.warn("Service: No data found for BRRS_M_DEP3 report. Returning empty result.");
//			return new byte[0];
//		}
//
//		String templateDir = env.getProperty("output.exportpathtemp");
//		String templateFileName = filename;
//		System.out.println(filename);
//		Path templatePath = Paths.get(templateDir, templateFileName);
//		System.out.println(templatePath);
//
//		logger.info("Service: Attempting to load template from path: {}", templatePath.toAbsolutePath());
//
//		if (!Files.exists(templatePath)) {
//			// This specific exception will be caught by the controller.
//			throw new FileNotFoundException("Template file not found at: " + templatePath.toAbsolutePath());
//		}
//		if (!Files.isReadable(templatePath)) {
//			// A specific exception for permission errors.
//			throw new SecurityException(
//					"Template file exists but is not readable (check permissions): " + templatePath.toAbsolutePath());
//		}
//
//		// This try-with-resources block is perfect. It guarantees all resources are
//		// closed automatically.
//		try (InputStream templateInputStream = Files.newInputStream(templatePath);
//				Workbook workbook = WorkbookFactory.create(templateInputStream);
//				ByteArrayOutputStream out = new ByteArrayOutputStream()) {
//
//			Sheet sheet = workbook.getSheetAt(0);
//
//			// --- Style Definitions ---
//			CreationHelper createHelper = workbook.getCreationHelper();
//
//			CellStyle dateStyle = workbook.createCellStyle();
//			dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd-MM-yyyy"));
//			dateStyle.setBorderBottom(BorderStyle.THIN);
//			dateStyle.setBorderTop(BorderStyle.THIN);
//			dateStyle.setBorderLeft(BorderStyle.THIN);
//			dateStyle.setBorderRight(BorderStyle.THIN);
//
//			CellStyle textStyle = workbook.createCellStyle();
//			textStyle.setBorderBottom(BorderStyle.THIN);
//			textStyle.setBorderTop(BorderStyle.THIN);
//			textStyle.setBorderLeft(BorderStyle.THIN);
//			textStyle.setBorderRight(BorderStyle.THIN);
//
//			// Create the font
//			Font font = workbook.createFont();
//			font.setFontHeightInPoints((short) 8); // size 8
//			font.setFontName("Arial");
//
//			CellStyle numberStyle = workbook.createCellStyle();
//			// numberStyle.setDataFormat(createHelper.createDataFormat().getFormat("0.000"));
//			numberStyle.setBorderBottom(BorderStyle.THIN);
//			numberStyle.setBorderTop(BorderStyle.THIN);
//			numberStyle.setBorderLeft(BorderStyle.THIN);
//			numberStyle.setBorderRight(BorderStyle.THIN);
//			numberStyle.setFont(font);
//			// --- End of Style Definitions ---
//
//			int startRow = 10;
//
//			if (!dataList.isEmpty()) {
//				for (int i = 0; i < dataList.size(); i++) {
//					
//					M_DEP3_Resub_Summary_Entity record = dataList.get(i);
//					M_DEP3_Resub_Archival_Summary_Entity record = dataList1.get(i);
//					
//					System.out.println("rownumber=" + startRow + i);
//					Row row = sheet.getRow(startRow + i);
//					if (row == null) {
//						row = sheet.createRow(startRow + i);
//					}
////EMAIL
//
//					// R11 Col B
//            
//Cell R11cell1 = row.createCell(1);
//if (record.getR11_ex_rate_buy() != null) {
//    R11cell1.setCellValue(record.getR11_ex_rate_buy().doubleValue());
//    R11cell1.setCellStyle(numberStyle);
//} else {
//    R11cell1.setCellValue("");
//    R11cell1.setCellStyle(textStyle);
//}
//
//// R11 Col C
//Cell R11cell2 = row.createCell(2);
//if (record.getR11_ex_rate_mid() != null) {
//    R11cell2.setCellValue(record.getR11_ex_rate_mid().doubleValue());
//    R11cell2.setCellStyle(numberStyle);
//} else {
//    R11cell2.setCellValue("");
//    R11cell2.setCellStyle(textStyle);
//}
//
//// R11 Col D
//Cell R11cell3 = row.createCell(3);
//if (record.getR11_ex_rate_sell() != null) {
//    R11cell3.setCellValue(record.getR11_ex_rate_sell().doubleValue());
//    R11cell3.setCellStyle(numberStyle);
//} else {
//    R11cell3.setCellValue("");
//    R11cell3.setCellStyle(textStyle);
//}
//
//// R11 Col E
//Cell R11cell4 = row.createCell(4);
//if (record.getR11_current()!= null) {
//    R11cell4.setCellValue(record.getR11_current().doubleValue());
//    R11cell4.setCellStyle(numberStyle);
//} else {
//    R11cell4.setCellValue("");
//    R11cell1.setCellStyle(textStyle);
//}
//
//// R11 Col F
//Cell R11cell5 = row.createCell(5);
//if (record.getR11_call() != null) {
//    R11cell5.setCellValue(record.getR11_call().doubleValue());
//    R11cell5.setCellStyle(numberStyle);
//} else {
//    R11cell5.setCellValue("");
//    R11cell5.setCellStyle(textStyle);
//}
//
//// R11 Col G
//Cell R11cell6 = row.createCell(6);
//if (record.getR11_savings() != null) {
//    R11cell6.setCellValue(record.getR11_savings().doubleValue());
//    R11cell6.setCellStyle(numberStyle);
//} else {
//    R11cell6.setCellValue("");
//    R11cell6.setCellStyle(textStyle);
//	
//}
//
//// R11 Col H
//Cell R11cell7 = row.createCell(7);
//if (record.getR11_notice_0to31()!= null) {
//    R11cell7.setCellValue(record.getR11_notice_0to31().doubleValue());
//    R11cell7.setCellStyle(numberStyle);
//} else {
//    R11cell7.setCellValue("");
//    R11cell7.setCellStyle(textStyle);
//	
//}
//
//// R11 Col I
//Cell R11cell8= row.createCell(8);
//if (record.getR11_notice_32to88() != null) {
//    R11cell8.setCellValue(record.getR11_notice_32to88().doubleValue());
//    R11cell8.setCellStyle(numberStyle);
//} else {
//    R11cell8.setCellValue("");
//    R11cell8.setCellStyle(textStyle);
//}
//
//// R11 Col J
//Cell R11cell9 = row.createCell(9);
//if (record.getR11_fix_depo_91_day_depo() != null) {
//    R11cell9.setCellValue(record.getR11_fix_depo_91_day_depo().doubleValue());
//    R11cell9.setCellStyle(numberStyle);
//} else {
//    R11cell9.setCellValue("");
//    R11cell9.setCellStyle(textStyle);
//}
//
//// R11 Col K
//Cell R11cell10 = row.createCell(10);
//if (record.getR11_fix_depo_1to2() != null) {
//    R11cell10.setCellValue(record.getR11_fix_depo_1to2().doubleValue());
//    R11cell10.setCellStyle(numberStyle);
//} else {
//    R11cell10.setCellValue("");
//    R11cell10.setCellStyle(textStyle);
//}
//
//// R11 Col L
//Cell R11cell11 = row.createCell(11);
//if (record.getR11_fix_depo_4to6() != null) {
//    R11cell11.setCellValue(record.getR11_fix_depo_4to6().doubleValue());
//    R11cell11.setCellStyle(numberStyle);
//} else {
//    R11cell11.setCellValue("");
//    R11cell11.setCellStyle(textStyle);
//}
//
//// R11 Col M
//Cell R11cell12 = row.createCell(12);
//if (record.getR11_fix_depo_7to12() != null) {
//    R11cell12.setCellValue(record.getR11_fix_depo_7to12().doubleValue());
//    R11cell12.setCellStyle(numberStyle);
//} else {
//    R11cell12.setCellValue("");
//    R11cell12.setCellStyle(textStyle);
//}
//
//// R11 Col N
//Cell R11cell13 = row.createCell(13);
//if (record.getR11_fix_depo_13to18()!= null) {
//    R11cell13.setCellValue(record.getR11_fix_depo_13to18().doubleValue());
//    R11cell13.setCellStyle(numberStyle);
//} else {
//    R11cell13.setCellValue("");
//    R11cell13.setCellStyle(textStyle);
//}
//
//// R11 Col O
//Cell R11cell14 = row.createCell(14);
//if (record.getR11_fix_depo_19to24()!= null) {
//    R11cell14.setCellValue(record.getR11_fix_depo_19to24().doubleValue());
//    R11cell14.setCellStyle(numberStyle);
//} else {
//    R11cell14.setCellValue("");
//    R11cell14.setCellStyle(textStyle);
//}
//
//// R11 Col P
//Cell R11cell15 = row.createCell(15);
//if (record.getR11_fix_depo_over24()!= null) {
//    R11cell15.setCellValue(record.getR11_fix_depo_over24().doubleValue());
//    R11cell15.setCellStyle(numberStyle);
//} else {
//    R11cell15.setCellValue("");
//    R11cell15.setCellStyle(textStyle);
//}
//
//
//// R11 Col Q
//Cell R11cell16 = row.createCell(16);
//if (record.getR11_cer_of_depo()!= null) {
//    R11cell16.setCellValue(record.getR11_cer_of_depo().doubleValue());
//    R11cell16.setCellStyle(numberStyle);
//} else {
//    R11cell16.setCellValue("");
//    R11cell16.setCellStyle(textStyle);
// 
//}
//
//// R11 Col S
//Cell R11cell18 = row.createCell(18);
//if (record.getR11_pula_equivalent () != null) {
//    R11cell18.setCellValue(record.getR11_pula_equivalent().doubleValue());
//    R11cell18.setCellStyle(numberStyle);
//} else {
//    R11cell18.setCellValue("");
//    R11cell18.setCellStyle(textStyle);
//}
// 
//
//// R11 Col T
//Cell R11cell19 = row.createCell(19);
//if (record.getR11_avg_pula_equivalent ()!= null) {
//    R11cell19.setCellValue(record.getR11_avg_pula_equivalent().doubleValue());
//    R11cell19.setCellStyle(numberStyle);
//} else {
//    R11cell19.setCellValue("");
//    R11cell19.setCellStyle(textStyle);
//}
//row = sheet.getRow(11);
//// R12 Col B
//Cell R12cell1 = row.createCell(1);
//if (record.getR12_ex_rate_buy ()!= null) {
//    R12cell1.setCellValue(record.getR12_ex_rate_buy().doubleValue());
//    R12cell1.setCellStyle(numberStyle);
//} else {
//    R12cell1.setCellValue("");
//    R12cell1.setCellStyle(textStyle);
//}
//
//// R12 Col C
//Cell R12cell2 = row.createCell(2);
//if (record.getR12_ex_rate_mid() != null) {
//    R12cell2.setCellValue(record.getR12_ex_rate_mid().doubleValue());
//    R12cell2.setCellStyle(numberStyle);
//} else {
//    R12cell2.setCellValue("");
//    R12cell2.setCellStyle(textStyle);
//}
//
//// R12 Col D
//Cell R12cell3 = row.createCell(3);
//if (record.getR12_ex_rate_sell() != null) {
//    R12cell3.setCellValue(record.getR12_ex_rate_sell().doubleValue());
//    R12cell3.setCellStyle(numberStyle);
//} else {
//    R12cell3.setCellValue("");
//    R12cell3.setCellStyle(textStyle);
//}
//
//// R12 Col E
//Cell R12cell4 = row.createCell(4);
//if (record.getR12_current() != null) {
//    R12cell4.setCellValue(record.getR12_current().doubleValue());
//    R12cell4.setCellStyle(numberStyle);
//} else {
//    R12cell4.setCellValue("");
//    R12cell1.setCellStyle(textStyle);
//}
//
//// R12 Col F
//Cell R12cell5 = row.createCell(5);
//if (record.getR12_call() != null) {
//    R12cell5.setCellValue(record.getR12_call().doubleValue());
//    R12cell5.setCellStyle(numberStyle);
//} else {
//    R12cell5.setCellValue("");
//    R12cell5.setCellStyle(textStyle);
//}
//
//// R12 Col G
//Cell R12cell6 = row.createCell(6);
//if (record.getR12_savings() != null) {
//    R12cell6.setCellValue(record.getR12_savings().doubleValue());
//    R12cell6.setCellStyle(numberStyle);
//} else {
//    R12cell6.setCellValue("");
//    R12cell6.setCellStyle(textStyle);
//	
//}
//
//// R12 Col H
//Cell R12cell7 = row.createCell(7);
//if (record.getR12_notice_0to31()!= null) {
//    R12cell7.setCellValue(record.getR12_notice_0to31().doubleValue());
//    R12cell7.setCellStyle(numberStyle);
//} else {
//    R12cell7.setCellValue("");
//    R12cell7.setCellStyle(textStyle);
//	
//}
//
//// R12 Col I
//Cell R12cell8= row.createCell(8);
//if (record.getR12_notice_32to88() != null) {
//    R12cell8.setCellValue(record.getR12_notice_32to88().doubleValue());
//    R12cell8.setCellStyle(numberStyle);
//} else {
//    R12cell8.setCellValue("");
//    R12cell8.setCellStyle(textStyle);
//}
//
//// R12 Col J
//Cell R12cell9 = row.createCell(9);
//if (record.getR12_fix_depo_91_day_depo() != null) {
//    R12cell9.setCellValue(record.getR12_fix_depo_91_day_depo().doubleValue());
//    R12cell9.setCellStyle(numberStyle);
//} else {
//    R12cell9.setCellValue("");
//    R12cell9.setCellStyle(textStyle);
//}
//
//// R12 Col K
//Cell R12cell10 = row.createCell(10);
//if (record.getR12_fix_depo_1to2() != null) {
//    R12cell10.setCellValue(record.getR12_fix_depo_1to2().doubleValue());
//    R12cell10.setCellStyle(numberStyle);
//} else {
//    R12cell10.setCellValue("");
//    R12cell10.setCellStyle(textStyle);
//}
//
//// R12 Col L
//Cell R12cell11 = row.createCell(11);
//if (record.getR12_fix_depo_4to6() != null) {
//    R12cell11.setCellValue(record.getR12_fix_depo_4to6().doubleValue());
//    R12cell11.setCellStyle(numberStyle);
//} else {
//    R12cell11.setCellValue("");
//    R12cell11.setCellStyle(textStyle);
//}
//
//// R12 Col M
//Cell R12cell12 = row.createCell(12);
//if (record.getR12_fix_depo_7to12() != null) {
//    R12cell12.setCellValue(record.getR12_fix_depo_7to12().doubleValue());
//    R12cell12.setCellStyle(numberStyle);
//} else {
//    R12cell12.setCellValue("");
//    R12cell12.setCellStyle(textStyle);
//}
//
//// R12 Col N
//Cell R12cell13 = row.createCell(13);
//if (record.getR12_fix_depo_13to18()!= null) {
//    R12cell13.setCellValue(record.getR12_fix_depo_13to18().doubleValue());
//    R12cell13.setCellStyle(numberStyle);
//} else {
//    R12cell13.setCellValue("");
//    R12cell13.setCellStyle(textStyle);
//}
//
//// R12 Col O
//Cell R12cell14 = row.createCell(14);
//if (record.getR12_fix_depo_19to24()!= null) {
//    R12cell14.setCellValue(record.getR12_fix_depo_19to24().doubleValue());
//    R12cell14.setCellStyle(numberStyle);
//} else {
//    R12cell14.setCellValue("");
//    R12cell14.setCellStyle(textStyle);
//}
//
//// R12 Col P
//Cell R12cell15 = row.createCell(15);
//if (record.getR12_fix_depo_over24() != null) {
//    R12cell15.setCellValue(record.getR12_fix_depo_over24().doubleValue());
//    R12cell15.setCellStyle(numberStyle);
//} else {
//    R12cell15.setCellValue("");
//    R12cell15.setCellStyle(textStyle);
//}
//
//
//// R12 Col Q
//Cell R12cell16 = row.createCell(16);
//if (record.getR12_cer_of_depo() != null) {
//    R12cell16.setCellValue(record.getR12_cer_of_depo().doubleValue());
//    R12cell16.setCellStyle(numberStyle);
//} else {
//    R12cell16.setCellValue("");
//    R12cell16.setCellStyle(textStyle);
//}
//
//// R12 Col S
//Cell R12cell18 = row.createCell(18);
//if (record.getR12_pula_equivalent() != null) {
//    R12cell18.setCellValue(record.getR12_pula_equivalent().doubleValue());
//    R12cell18.setCellStyle(numberStyle);
//} else {
//    R12cell18.setCellValue("");
//    R12cell18.setCellStyle(textStyle);
//}
// 
//
//// R12 Col T
//Cell R12cell19 = row.createCell(19);
//if (record.getR12_avg_pula_equivalent() != null) {
//    R12cell19.setCellValue(record.getR12_avg_pula_equivalent().doubleValue());
//    R12cell19.setCellStyle(numberStyle);
//} else {
//    R12cell19.setCellValue("");
//    R12cell19.setCellStyle(textStyle);
//}
//
//// R13 Col B
//row = sheet.getRow(12);
//Cell R13cell1 = row.createCell(1);
//if (record.getR13_ex_rate_buy() != null) {
//    R13cell1.setCellValue(record.getR13_ex_rate_buy().doubleValue());
//    R13cell1.setCellStyle(numberStyle);
//} else {
//    R13cell1.setCellValue("");
//    R13cell1.setCellStyle(textStyle);
//}
//
//// R13 Col C
//Cell R13cell2 = row.createCell(2);
//if (record.getR13_ex_rate_mid() != null) {
//    R13cell2.setCellValue(record.getR13_ex_rate_mid().doubleValue());
//    R13cell2.setCellStyle(numberStyle);
//} else {
//    R13cell2.setCellValue("");
//    R13cell2.setCellStyle(textStyle);
//}
//
//// R13 Col D
//Cell R13cell3 = row.createCell(3);
//if (record.getR13_ex_rate_sell() != null) {
//    R13cell3.setCellValue(record.getR13_ex_rate_sell().doubleValue());
//    R13cell3.setCellStyle(numberStyle);
//} else {
//    R13cell3.setCellValue("");
//    R13cell3.setCellStyle(textStyle);
//}
//
//// R13 Col E
//Cell R13cell4 = row.createCell(4);
//if (record.getR13_current() != null) {
//    R13cell4.setCellValue(record.getR13_current().doubleValue());
//    R13cell4.setCellStyle(numberStyle);
//} else {
//    R13cell4.setCellValue("");
//    R13cell1.setCellStyle(textStyle);
//}
//
//// R13 Col F
//Cell R13cell5 = row.createCell(5);
//if (record.getR13_call() != null) {
//    R13cell5.setCellValue(record.getR13_call().doubleValue());
//    R13cell5.setCellStyle(numberStyle);
//} else {
//    R13cell5.setCellValue("");
//    R13cell5.setCellStyle(textStyle);
//}
//
//// R13 Col G
//Cell R13cell6 = row.createCell(6);
//if (record.getR13_savings() != null) {
//    R13cell6.setCellValue(record.getR13_savings().doubleValue());
//    R13cell6.setCellStyle(numberStyle);
//} else {
//    R13cell6.setCellValue("");
//    R13cell6.setCellStyle(textStyle);
//	
//}
//
//// R13 Col H
//Cell R13cell7 = row.createCell(7);
//if (record.getR13_notice_0to31()!= null) {
//    R13cell7.setCellValue(record.getR13_notice_0to31().doubleValue());
//    R13cell7.setCellStyle(numberStyle);
//} else {
//    R13cell7.setCellValue("");
//    R13cell7.setCellStyle(textStyle);
//	
//}
//
//// R13 Col I
//Cell R13cell8= row.createCell(8);
//if (record.getR13_notice_32to88() != null) {
//    R13cell8.setCellValue(record.getR13_notice_32to88().doubleValue());
//    R13cell8.setCellStyle(numberStyle);
//} else {
//    R13cell8.setCellValue("");
//    R13cell8.setCellStyle(textStyle);
//}
//
//// R13 Col J
//Cell R13cell9 = row.createCell(9);
//if (record.getR13_fix_depo_91_day_depo() != null) {
//    R13cell9.setCellValue(record.getR13_fix_depo_91_day_depo().doubleValue());
//    R13cell9.setCellStyle(numberStyle);
//} else {
//    R13cell9.setCellValue("");
//    R13cell9.setCellStyle(textStyle);
//}
//
//// R13 Col K
//Cell R13cell10 = row.createCell(10);
//if (record.getR13_fix_depo_1to2() != null) {
//    R13cell10.setCellValue(record.getR13_fix_depo_1to2().doubleValue());
//    R13cell10.setCellStyle(numberStyle);
//} else {
//    R13cell10.setCellValue("");
//    R13cell10.setCellStyle(textStyle);
//}
//
//// R13 Col L
//Cell R13cell11 = row.createCell(11);
//if (record.getR13_fix_depo_4to6() != null) {
//    R13cell11.setCellValue(record.getR13_fix_depo_4to6().doubleValue());
//    R13cell11.setCellStyle(numberStyle);
//} else {
//    R13cell11.setCellValue("");
//    R13cell11.setCellStyle(textStyle);
//}
//
//// R13 Col M
//Cell R13cell12 = row.createCell(12);
//if (record.getR13_fix_depo_7to12() != null) {
//    R13cell12.setCellValue(record.getR13_fix_depo_7to12().doubleValue());
//    R13cell12.setCellStyle(numberStyle);
//} else {
//    R13cell12.setCellValue("");
//    R13cell12.setCellStyle(textStyle);
//}
//
//// R13 Col N
//Cell R13cell13 = row.createCell(13);
//if (record.getR13_fix_depo_13to18()!= null) {
//    R13cell13.setCellValue(record.getR13_fix_depo_13to18().doubleValue());
//    R13cell13.setCellStyle(numberStyle);
//} else {
//    R13cell13.setCellValue("");
//    R13cell13.setCellStyle(textStyle);
//}
//
//// R13 Col O
//Cell R13cell14 = row.createCell(14);
//if (record.getR13_fix_depo_19to24()!= null) {
//    R13cell14.setCellValue(record.getR13_fix_depo_19to24().doubleValue());
//    R13cell14.setCellStyle(numberStyle);
//} else {
//    R13cell14.setCellValue("");
//    R13cell14.setCellStyle(textStyle);
//}
//
//// R13 Col P
//Cell R13cell15 = row.createCell(15);
//if (record.getR13_fix_depo_over24() != null) {
//    R13cell15.setCellValue(record.getR13_fix_depo_over24().doubleValue());
//    R13cell15.setCellStyle(numberStyle);
//} else {
//    R13cell15.setCellValue("");
//    R13cell15.setCellStyle(textStyle);
//}
//
//
//// R13 Col Q
//Cell R13cell16 = row.createCell(16);
//if (record.getR13_cer_of_depo() != null) {
//    R13cell16.setCellValue(record.getR13_cer_of_depo().doubleValue());
//    R13cell16.setCellStyle(numberStyle);
//} else {
//    R13cell16.setCellValue("");
//    R13cell16.setCellStyle(textStyle);
//}
//
//// R13 Col S
//Cell R13cell18 = row.createCell(18);
//if (record.getR13_pula_equivalent() != null) {
//    R13cell18.setCellValue(record.getR13_pula_equivalent().doubleValue());
//    R13cell18.setCellStyle(numberStyle);
//} else {
//    R13cell18.setCellValue("");
//    R13cell18.setCellStyle(textStyle);
//}
// 
//
//// R13 Col T
//Cell R13cell19 = row.createCell(19);
//if (record.getR13_avg_pula_equivalent() != null) {
//    R13cell19.setCellValue(record.getR13_avg_pula_equivalent().doubleValue());
//    R13cell19.setCellStyle(numberStyle);
//} else {
//    R13cell19.setCellValue("");
//    R13cell19.setCellStyle(textStyle);
//}
//
//// R14 Col B
//row = sheet.getRow(13);
//Cell R14cell1 = row.createCell(1);
//if (record.getR14_ex_rate_buy() != null) {
//    R14cell1.setCellValue(record.getR14_ex_rate_buy().doubleValue());
//    R14cell1.setCellStyle(numberStyle);
//} else {
//    R14cell1.setCellValue("");
//    R14cell1.setCellStyle(textStyle);
//}
//
//// R14 Col C
//Cell R14cell2 = row.createCell(2);
//if (record.getR14_ex_rate_mid() != null) {
//    R14cell2.setCellValue(record.getR14_ex_rate_mid().doubleValue());
//    R14cell2.setCellStyle(numberStyle);
//} else {
//    R14cell2.setCellValue("");
//    R14cell2.setCellStyle(textStyle);
//}
//
//// R14 Col D
//Cell R14cell3 = row.createCell(3);
//if (record.getR14_ex_rate_sell() != null) {
//    R14cell3.setCellValue(record.getR14_ex_rate_sell().doubleValue());
//    R14cell3.setCellStyle(numberStyle);
//} else {
//    R14cell3.setCellValue("");
//    R14cell3.setCellStyle(textStyle);
//}
//
//// R14 Col E
//Cell R14cell4 = row.createCell(4);
//if (record.getR14_current() != null) {
//    R14cell4.setCellValue(record.getR14_current().doubleValue());
//    R14cell4.setCellStyle(numberStyle);
//} else {
//    R14cell4.setCellValue("");
//    R14cell1.setCellStyle(textStyle);
//}
//
//// R14 Col F
//Cell R14cell5 = row.createCell(5);
//if (record.getR14_call() != null) {
//    R14cell5.setCellValue(record.getR14_call().doubleValue());
//    R14cell5.setCellStyle(numberStyle);
//} else {
//    R14cell5.setCellValue("");
//    R14cell5.setCellStyle(textStyle);
//}
//
//// R14 Col G
//Cell R14cell6 = row.createCell(6);
//if (record.getR14_savings() != null) {
//    R14cell6.setCellValue(record.getR14_savings().doubleValue());
//    R14cell6.setCellStyle(numberStyle);
//} else {
//    R14cell6.setCellValue("");
//    R14cell6.setCellStyle(textStyle);
//	
//}
//
//// R14 Col H
//Cell R14cell7 = row.createCell(7);
//if (record.getR14_notice_0to31()!= null) {
//    R14cell7.setCellValue(record.getR14_notice_0to31().doubleValue());
//    R14cell7.setCellStyle(numberStyle);
//} else {
//    R14cell7.setCellValue("");
//    R14cell7.setCellStyle(textStyle);
//	
//}
//
//// R14 Col I
//Cell R14cell8= row.createCell(8);
//if (record.getR14_notice_32to88() != null) {
//    R14cell8.setCellValue(record.getR14_notice_32to88().doubleValue());
//    R14cell8.setCellStyle(numberStyle);
//} else {
//    R14cell8.setCellValue("");
//    R14cell8.setCellStyle(textStyle);
//}
//
//// R14 Col J
//Cell R14cell9 = row.createCell(9);
//if (record.getR14_fix_depo_91_day_depo() != null) {
//    R14cell9.setCellValue(record.getR14_fix_depo_91_day_depo().doubleValue());
//    R14cell9.setCellStyle(numberStyle);
//} else {
//    R14cell9.setCellValue("");
//    R14cell9.setCellStyle(textStyle);
//}
//
//// R14 Col K
//Cell R14cell10 = row.createCell(10);
//if (record.getR14_fix_depo_1to2() != null) {
//    R14cell10.setCellValue(record.getR14_fix_depo_1to2().doubleValue());
//    R14cell10.setCellStyle(numberStyle);
//} else {
//    R14cell10.setCellValue("");
//    R14cell10.setCellStyle(textStyle);
//}
//
//// R14 Col L
//Cell R14cell11 = row.createCell(11);
//if (record.getR14_fix_depo_4to6() != null) {
//    R14cell11.setCellValue(record.getR14_fix_depo_4to6().doubleValue());
//    R14cell11.setCellStyle(numberStyle);
//} else {
//    R14cell11.setCellValue("");
//    R14cell11.setCellStyle(textStyle);
//}
//
//// R14 Col M
//Cell R14cell12 = row.createCell(12);
//if (record.getR14_fix_depo_7to12() != null) {
//    R14cell12.setCellValue(record.getR14_fix_depo_7to12().doubleValue());
//    R14cell12.setCellStyle(numberStyle);
//} else {
//    R14cell12.setCellValue("");
//    R14cell12.setCellStyle(textStyle);
//}
//
//// R14 Col N
//Cell R14cell13 = row.createCell(13);
//if (record.getR14_fix_depo_13to18()!= null) {
//    R14cell13.setCellValue(record.getR14_fix_depo_13to18().doubleValue());
//    R14cell13.setCellStyle(numberStyle);
//} else {
//    R14cell13.setCellValue("");
//    R14cell13.setCellStyle(textStyle);
//}
//
//// R14 Col O
//Cell R14cell14 = row.createCell(14);
//if (record.getR14_fix_depo_19to24()!= null) {
//    R14cell14.setCellValue(record.getR14_fix_depo_19to24().doubleValue());
//    R14cell14.setCellStyle(numberStyle);
//} else {
//    R14cell14.setCellValue("");
//    R14cell14.setCellStyle(textStyle);
//}
//
//// R14 Col P
//Cell R14cell15 = row.createCell(15);
//if (record.getR14_fix_depo_over24() != null) {
//    R14cell15.setCellValue(record.getR14_fix_depo_over24().doubleValue());
//    R14cell15.setCellStyle(numberStyle);
//} else {
//    R14cell15.setCellValue("");
//    R14cell15.setCellStyle(textStyle);
//}
//
//
//// R14 Col Q
//Cell R14cell16 = row.createCell(16);
//if (record.getR14_cer_of_depo() != null) {
//    R14cell16.setCellValue(record.getR14_cer_of_depo().doubleValue());
//    R14cell16.setCellStyle(numberStyle);
//} else {
//    R14cell16.setCellValue("");
//    R14cell16.setCellStyle(textStyle);
//}
//
//// R14 Col S
//Cell R14cell18 = row.createCell(18);
//if (record.getR14_pula_equivalent() != null) {
//    R14cell18.setCellValue(record.getR14_pula_equivalent().doubleValue());
//    R14cell18.setCellStyle(numberStyle);
//} else {
//    R14cell18.setCellValue("");
//    R14cell18.setCellStyle(textStyle);
//}
// 
//
//// R14 Col T
//Cell R14cell19 = row.createCell(19);
//if (record.getR14_avg_pula_equivalent() != null) {
//    R14cell19.setCellValue(record.getR14_avg_pula_equivalent().doubleValue());
//    R14cell19.setCellStyle(numberStyle);
//} else {
//    R14cell19.setCellValue("");
//    R14cell19.setCellStyle(textStyle);
//}
//
//// R15 Col B
//row = sheet.getRow(14);
//Cell R15cell1 = row.createCell(1);
//if (record.getR15_ex_rate_buy() != null) {
//    R15cell1.setCellValue(record.getR15_ex_rate_buy().doubleValue());
//    R15cell1.setCellStyle(numberStyle);
//} else {
//    R15cell1.setCellValue("");
//    R15cell1.setCellStyle(textStyle);
//}
//
//// R15 Col C
//Cell R15cell2 = row.createCell(2);
//if (record.getR15_ex_rate_mid() != null) {
//    R15cell2.setCellValue(record.getR15_ex_rate_mid().doubleValue());
//    R15cell2.setCellStyle(numberStyle);
//} else {
//    R15cell2.setCellValue("");
//    R15cell2.setCellStyle(textStyle);
//}
//
//// R15 Col D
//Cell R15cell3 = row.createCell(3);
//if (record.getR15_ex_rate_sell() != null) {
//    R15cell3.setCellValue(record.getR15_ex_rate_sell().doubleValue());
//    R15cell3.setCellStyle(numberStyle);
//} else {
//    R15cell3.setCellValue("");
//    R15cell3.setCellStyle(textStyle);
//}
//
//// R15 Col E
//Cell R15cell4 = row.createCell(4);
//if (record.getR15_current() != null) {
//    R15cell4.setCellValue(record.getR15_current().doubleValue());
//    R15cell4.setCellStyle(numberStyle);
//} else {
//    R15cell4.setCellValue("");
//    R15cell1.setCellStyle(textStyle);
//}
//
//// R15 Col F
//Cell R15cell5 = row.createCell(5);
//if (record.getR15_call() != null) {
//    R15cell5.setCellValue(record.getR15_call().doubleValue());
//    R15cell5.setCellStyle(numberStyle);
//} else {
//    R15cell5.setCellValue("");
//    R15cell5.setCellStyle(textStyle);
//}
//
//// R15 Col G
//Cell R15cell6 = row.createCell(6);
//if (record.getR15_savings() != null) {
//    R15cell6.setCellValue(record.getR15_savings().doubleValue());
//    R15cell6.setCellStyle(numberStyle);
//} else {
//    R15cell6.setCellValue("");
//    R15cell6.setCellStyle(textStyle);
//	
//}
//
//// R15 Col H
//Cell R15cell7 = row.createCell(7);
//if (record.getR15_notice_0to31()!= null) {
//    R15cell7.setCellValue(record.getR15_notice_0to31().doubleValue());
//    R15cell7.setCellStyle(numberStyle);
//} else {
//    R15cell7.setCellValue("");
//    R15cell7.setCellStyle(textStyle);
//	
//}
//
//// R15 Col I
//Cell R15cell8= row.createCell(8);
//if (record.getR15_notice_32to88() != null) {
//    R15cell8.setCellValue(record.getR15_notice_32to88().doubleValue());
//    R15cell8.setCellStyle(numberStyle);
//} else {
//    R15cell8.setCellValue("");
//    R15cell8.setCellStyle(textStyle);
//}
//
//// R15 Col J
//Cell R15cell9 = row.createCell(9);
//if (record.getR15_fix_depo_91_day_depo() != null) {
//    R15cell9.setCellValue(record.getR15_fix_depo_91_day_depo().doubleValue());
//    R15cell9.setCellStyle(numberStyle);
//} else {
//    R15cell9.setCellValue("");
//    R15cell9.setCellStyle(textStyle);
//}
//
//// R15 Col K
//Cell R15cell10 = row.createCell(10);
//if (record.getR15_fix_depo_1to2() != null) {
//    R15cell10.setCellValue(record.getR15_fix_depo_1to2().doubleValue());
//    R15cell10.setCellStyle(numberStyle);
//} else {
//    R15cell10.setCellValue("");
//    R15cell10.setCellStyle(textStyle);
//}
//
//// R15 Col L
//Cell R15cell11 = row.createCell(11);
//if (record.getR15_fix_depo_4to6() != null) {
//    R15cell11.setCellValue(record.getR15_fix_depo_4to6().doubleValue());
//    R15cell11.setCellStyle(numberStyle);
//} else {
//    R15cell11.setCellValue("");
//    R15cell11.setCellStyle(textStyle);
//}
//
//// R15 Col M
//Cell R15cell12 = row.createCell(12);
//if (record.getR15_fix_depo_7to12() != null) {
//    R15cell12.setCellValue(record.getR15_fix_depo_7to12().doubleValue());
//    R15cell12.setCellStyle(numberStyle);
//} else {
//    R15cell12.setCellValue("");
//    R15cell12.setCellStyle(textStyle);
//}
//
//// R15 Col N
//Cell R15cell13 = row.createCell(13);
//if (record.getR15_fix_depo_13to18()!= null) {
//    R15cell13.setCellValue(record.getR15_fix_depo_13to18().doubleValue());
//    R15cell13.setCellStyle(numberStyle);
//} else {
//    R15cell13.setCellValue("");
//    R15cell13.setCellStyle(textStyle);
//}
//
//// R15 Col O
//Cell R15cell14 = row.createCell(14);
//if (record.getR15_fix_depo_19to24()!= null) {
//    R15cell14.setCellValue(record.getR15_fix_depo_19to24().doubleValue());
//    R15cell14.setCellStyle(numberStyle);
//} else {
//    R15cell14.setCellValue("");
//    R15cell14.setCellStyle(textStyle);
//}
//
//// R15 Col P
//Cell R15cell15 = row.createCell(15);
//if (record.getR15_fix_depo_over24() != null) {
//    R15cell15.setCellValue(record.getR15_fix_depo_over24().doubleValue());
//    R15cell15.setCellStyle(numberStyle);
//} else {
//    R15cell15.setCellValue("");
//    R15cell15.setCellStyle(textStyle);
//}
//
//
//// R15 Col Q
//Cell R15cell16 = row.createCell(16);
//if (record.getR15_cer_of_depo() != null) {
//    R15cell16.setCellValue(record.getR15_cer_of_depo().doubleValue());
//    R15cell16.setCellStyle(numberStyle);
//} else {
//    R15cell16.setCellValue("");
//    R15cell16.setCellStyle(textStyle);
//}
//
//// R15 Col S
//Cell R15cell18 = row.createCell(18);
//if (record.getR15_pula_equivalent() != null) {
//    R15cell18.setCellValue(record.getR15_pula_equivalent().doubleValue());
//    R15cell18.setCellStyle(numberStyle);
//} else {
//    R15cell18.setCellValue("");
//    R15cell18.setCellStyle(textStyle);
//}
// 
//
//// R15 Col T
//Cell R15cell19 = row.createCell(19);
//if (record.getR15_avg_pula_equivalent() != null) {
//    R15cell19.setCellValue(record.getR15_avg_pula_equivalent().doubleValue());
//    R15cell19.setCellStyle(numberStyle);
//} else {
//    R15cell19.setCellValue("");
//    R15cell19.setCellStyle(textStyle);
//}
//
//// R16 Col B
//row = sheet.getRow(15);
//Cell R16cell1 = row.createCell(1);
//if (record.getR16_ex_rate_buy() != null) {
//    R16cell1.setCellValue(record.getR16_ex_rate_buy().doubleValue());
//    R16cell1.setCellStyle(numberStyle);
//} else {
//    R16cell1.setCellValue("");
//    R16cell1.setCellStyle(textStyle);
//}
//
//// R16 Col C
//Cell R16cell2 = row.createCell(2);
//if (record.getR16_ex_rate_mid() != null) {
//    R16cell2.setCellValue(record.getR16_ex_rate_mid().doubleValue());
//    R16cell2.setCellStyle(numberStyle);
//} else {
//    R16cell2.setCellValue("");
//    R16cell2.setCellStyle(textStyle);
//}
//
//// R16 Col D
//Cell R16cell3 = row.createCell(3);
//if (record.getR16_ex_rate_sell() != null) {
//    R16cell3.setCellValue(record.getR16_ex_rate_sell().doubleValue());
//    R16cell3.setCellStyle(numberStyle);
//} else {
//    R16cell3.setCellValue("");
//    R16cell3.setCellStyle(textStyle);
//}
//
//// R16 Col E
//Cell R16cell4 = row.createCell(4);
//if (record.getR16_current() != null) {
//    R16cell4.setCellValue(record.getR16_current().doubleValue());
//    R16cell4.setCellStyle(numberStyle);
//} else {
//    R16cell4.setCellValue("");
//    R16cell1.setCellStyle(textStyle);
//}
//
//// R16 Col F
//Cell R16cell5 = row.createCell(5);
//if (record.getR16_call() != null) {
//    R16cell5.setCellValue(record.getR16_call().doubleValue());
//    R16cell5.setCellStyle(numberStyle);
//} else {
//    R16cell5.setCellValue("");
//    R16cell5.setCellStyle(textStyle);
//}
//
//// R16 Col G
//Cell R16cell6 = row.createCell(6);
//if (record.getR16_savings() != null) {
//    R16cell6.setCellValue(record.getR16_savings().doubleValue());
//    R16cell6.setCellStyle(numberStyle);
//} else {
//    R16cell6.setCellValue("");
//    R16cell6.setCellStyle(textStyle);
//	
//}
//
//// R16 Col H
//Cell R16cell7 = row.createCell(7);
//if (record.getR16_notice_0to31()!= null) {
//    R16cell7.setCellValue(record.getR16_notice_0to31().doubleValue());
//    R16cell7.setCellStyle(numberStyle);
//} else {
//    R16cell7.setCellValue("");
//    R16cell7.setCellStyle(textStyle);
//	
//}
//
//// R16 Col I
//Cell R16cell8= row.createCell(8);
//if (record.getR16_notice_32to88() != null) {
//    R16cell8.setCellValue(record.getR16_notice_32to88().doubleValue());
//    R16cell8.setCellStyle(numberStyle);
//} else {
//    R16cell8.setCellValue("");
//    R16cell8.setCellStyle(textStyle);
//}
//
//// R16 Col J
//Cell R16cell9 = row.createCell(9);
//if (record.getR16_fix_depo_91_day_depo() != null) {
//    R16cell9.setCellValue(record.getR16_fix_depo_91_day_depo().doubleValue());
//    R16cell9.setCellStyle(numberStyle);
//} else {
//    R16cell9.setCellValue("");
//    R16cell9.setCellStyle(textStyle);
//}
//
//// R16 Col K
//Cell R16cell10 = row.createCell(10);
//if (record.getR16_fix_depo_1to2() != null) {
//    R16cell10.setCellValue(record.getR16_fix_depo_1to2().doubleValue());
//    R16cell10.setCellStyle(numberStyle);
//} else {
//    R16cell10.setCellValue("");
//    R16cell10.setCellStyle(textStyle);
//}
//
//// R16 Col L
//Cell R16cell11 = row.createCell(11);
//if (record.getR16_fix_depo_4to6() != null) {
//    R16cell11.setCellValue(record.getR16_fix_depo_4to6().doubleValue());
//    R16cell11.setCellStyle(numberStyle);
//} else {
//    R16cell11.setCellValue("");
//    R16cell11.setCellStyle(textStyle);
//}
//
//// R16 Col M
//Cell R16cell12 = row.createCell(12);
//if (record.getR16_fix_depo_7to12() != null) {
//    R16cell12.setCellValue(record.getR16_fix_depo_7to12().doubleValue());
//    R16cell12.setCellStyle(numberStyle);
//} else {
//    R16cell12.setCellValue("");
//    R16cell12.setCellStyle(textStyle);
//}
//
//// R16 Col N
//Cell R16cell13 = row.createCell(13);
//if (record.getR16_fix_depo_13to18()!= null) {
//    R16cell13.setCellValue(record.getR16_fix_depo_13to18().doubleValue());
//    R16cell13.setCellStyle(numberStyle);
//} else {
//    R16cell13.setCellValue("");
//    R16cell13.setCellStyle(textStyle);
//}
//
//// R16 Col O
//Cell R16cell14 = row.createCell(14);
//if (record.getR16_fix_depo_19to24()!= null) {
//    R16cell14.setCellValue(record.getR16_fix_depo_19to24().doubleValue());
//    R16cell14.setCellStyle(numberStyle);
//} else {
//    R16cell14.setCellValue("");
//    R16cell14.setCellStyle(textStyle);
//}
//
//// R16 Col P
//Cell R16cell15 = row.createCell(15);
//if (record.getR16_fix_depo_over24() != null) {
//    R16cell15.setCellValue(record.getR16_fix_depo_over24().doubleValue());
//    R16cell15.setCellStyle(numberStyle);
//} else {
//    R16cell15.setCellValue("");
//    R16cell15.setCellStyle(textStyle);
//
//}
//
//// R16 Col Q
//Cell R16cell16 = row.createCell(16);
//if (record.getR16_cer_of_depo() != null) {
//    R16cell16.setCellValue(record.getR16_cer_of_depo().doubleValue());
//    R16cell16.setCellStyle(numberStyle);
//} else {
//    R16cell16.setCellValue("");
//    R16cell16.setCellStyle(textStyle);
//}
//
//// R16 Col S
//Cell R16cell18 = row.createCell(18);
//if (record.getR16_pula_equivalent() != null) {
//    R16cell18.setCellValue(record.getR16_pula_equivalent().doubleValue());
//    R16cell18.setCellStyle(numberStyle);
//} else {
//    R16cell18.setCellValue("");
//    R16cell18.setCellStyle(textStyle);
//}
// 
//
//// R16 Col T
//Cell R16cell19 = row.createCell(19);
//if (record.getR16_avg_pula_equivalent() != null) {
//    R16cell19.setCellValue(record.getR16_avg_pula_equivalent().doubleValue());
//    R16cell19.setCellStyle(numberStyle);
//} else {
//    R16cell19.setCellValue("");
//    R16cell19.setCellStyle(textStyle);
//}
//
//// R17 Col B
//row = sheet.getRow(16);
//Cell R17cell1 = row.createCell(1);
//if (record.getR17_ex_rate_buy() != null) {
//    R17cell1.setCellValue(record.getR17_ex_rate_buy().doubleValue());
//    R17cell1.setCellStyle(numberStyle);
//} else {
//    R17cell1.setCellValue("");
//    R17cell1.setCellStyle(textStyle);
//}
//
//// R17 Col C
//Cell R17cell2 = row.createCell(2);
//if (record.getR17_ex_rate_mid() != null) {
//    R17cell2.setCellValue(record.getR17_ex_rate_mid().doubleValue());
//    R17cell2.setCellStyle(numberStyle);
//} else {
//    R17cell2.setCellValue("");
//    R17cell2.setCellStyle(textStyle);
//}
//
//// R17 Col D
//Cell R17cell3 = row.createCell(3);
//if (record.getR17_ex_rate_sell() != null) {
//    R17cell3.setCellValue(record.getR17_ex_rate_sell().doubleValue());
//    R17cell3.setCellStyle(numberStyle);
//} else {
//    R17cell3.setCellValue("");
//    R17cell3.setCellStyle(textStyle);
//}
//
//// R18 Col B
//row = sheet.getRow(17);
//Cell R18cell1 = row.createCell(1);
//if (record.getR18_ex_rate_buy() != null) {
//    R18cell1.setCellValue(record.getR18_ex_rate_buy().doubleValue());
//    R18cell1.setCellStyle(numberStyle);
//} else {
//    R18cell1.setCellValue("");
//    R18cell1.setCellStyle(textStyle);
//}
//
//// R18 Col C
//Cell R18cell2 = row.createCell(2);
//if (record.getR18_ex_rate_mid() != null) {
//    R18cell2.setCellValue(record.getR18_ex_rate_mid().doubleValue());
//    R18cell2.setCellStyle(numberStyle);
//} else {
//    R18cell2.setCellValue("");
//    R18cell2.setCellStyle(textStyle);
//}
//
//// R18 Col D
//Cell R18cell3 = row.createCell(3);
//if (record.getR18_ex_rate_sell() != null) {
//    R18cell3.setCellValue(record.getR18_ex_rate_sell().doubleValue());
//    R18cell3.setCellStyle(numberStyle);
//} else {
//    R18cell3.setCellValue("");
//    R18cell3.setCellStyle(textStyle);
//}
//
//// R18 Col E
//Cell R18cell4 = row.createCell(4);
//if (record.getR18_current() != null) {
//    R18cell4.setCellValue(record.getR18_current().doubleValue());
//    R18cell4.setCellStyle(numberStyle);
//} else {
//    R18cell4.setCellValue("");
//    R18cell1.setCellStyle(textStyle);
//}
//
//// R18 Col F
//Cell R18cell5 = row.createCell(5);
//if (record.getR18_call() != null) {
//    R18cell5.setCellValue(record.getR18_call().doubleValue());
//    R18cell5.setCellStyle(numberStyle);
//} else {
//    R18cell5.setCellValue("");
//    R18cell5.setCellStyle(textStyle);
//}
//
//// R18 Col G
//Cell R18cell6 = row.createCell(6);
//if (record.getR18_savings() != null) {
//    R18cell6.setCellValue(record.getR18_savings().doubleValue());
//    R18cell6.setCellStyle(numberStyle);
//} else {
//    R18cell6.setCellValue("");
//    R18cell6.setCellStyle(textStyle);
//	
//}
//
//// R18 Col H
//Cell R18cell7 = row.createCell(7);
//if (record.getR18_notice_0to31()!= null) {
//    R18cell7.setCellValue(record.getR18_notice_0to31().doubleValue());
//    R18cell7.setCellStyle(numberStyle);
//} else {
//    R18cell7.setCellValue("");
//    R18cell7.setCellStyle(textStyle);
//	
//}
//
//// R18 Col I
//Cell R18cell8= row.createCell(8);
//if (record.getR18_notice_32to88() != null) {
//    R18cell8.setCellValue(record.getR18_notice_32to88().doubleValue());
//    R18cell8.setCellStyle(numberStyle);
//} else {
//    R18cell8.setCellValue("");
//    R18cell8.setCellStyle(textStyle);
//}
//
//// R18 Col J
//Cell R18cell9 = row.createCell(9);
//if (record.getR18_fix_depo_91_day_depo() != null) {
//    R18cell9.setCellValue(record.getR18_fix_depo_91_day_depo().doubleValue());
//    R18cell9.setCellStyle(numberStyle);
//} else {
//    R18cell9.setCellValue("");
//    R18cell9.setCellStyle(textStyle);
//}
//
//// R18 Col K
//Cell R18cell10 = row.createCell(10);
//if (record.getR18_fix_depo_1to2() != null) {
//    R18cell10.setCellValue(record.getR18_fix_depo_1to2().doubleValue());
//    R18cell10.setCellStyle(numberStyle);
//} else {
//    R18cell10.setCellValue("");
//    R18cell10.setCellStyle(textStyle);
//}
//
//// R18 Col L
//Cell R18cell11 = row.createCell(11);
//if (record.getR18_fix_depo_4to6() != null) {
//    R18cell11.setCellValue(record.getR18_fix_depo_4to6().doubleValue());
//    R18cell11.setCellStyle(numberStyle);
//} else {
//    R18cell11.setCellValue("");
//    R18cell11.setCellStyle(textStyle);
//}
//
//// R18 Col M
//Cell R18cell12 = row.createCell(12);
//if (record.getR18_fix_depo_7to12() != null) {
//    R18cell12.setCellValue(record.getR18_fix_depo_7to12().doubleValue());
//    R18cell12.setCellStyle(numberStyle);
//} else {
//    R18cell12.setCellValue("");
//    R18cell12.setCellStyle(textStyle);
//}
//
//// R18 Col N
//Cell R18cell13 = row.createCell(13);
//if (record.getR18_fix_depo_13to18()!= null) {
//    R18cell13.setCellValue(record.getR18_fix_depo_13to18().doubleValue());
//    R18cell13.setCellStyle(numberStyle);
//} else {
//    R18cell13.setCellValue("");
//    R18cell13.setCellStyle(textStyle);
//}
//
//// R18 Col O
//Cell R18cell14 = row.createCell(14);
//if (record.getR18_fix_depo_19to24()!= null) {
//    R18cell14.setCellValue(record.getR18_fix_depo_19to24().doubleValue());
//    R18cell14.setCellStyle(numberStyle);
//} else {
//    R18cell14.setCellValue("");
//    R18cell14.setCellStyle(textStyle);
//}
//
//// R18 Col P
//Cell R18cell15 = row.createCell(15);
//if (record.getR18_fix_depo_over24() != null) {
//    R18cell15.setCellValue(record.getR18_fix_depo_over24().doubleValue());
//    R18cell15.setCellStyle(numberStyle);
//} else {
//    R18cell15.setCellValue("");
//    R18cell15.setCellStyle(textStyle);
//}
//
//
//// R18 Col Q
//Cell R18cell16 = row.createCell(16);
//if (record.getR18_cer_of_depo() != null) {
//    R18cell16.setCellValue(record.getR18_cer_of_depo().doubleValue());
//    R18cell16.setCellStyle(numberStyle);
//} else {
//    R18cell16.setCellValue("");
//    R18cell16.setCellStyle(textStyle);
//}
//// R18 Col R
//Cell R18cell17 = row.createCell(17);
//if (record.getR18_total() != null) {
//    R18cell17.setCellValue(record.getR18_total().doubleValue());
//    R18cell17.setCellStyle(numberStyle);
//} else {
//    R18cell17.setCellValue("");
//    R18cell17.setCellStyle(textStyle);
//}
//// R18 Col S
//Cell R18cell18 = row.createCell(18);
//if (record.getR18_pula_equivalent() != null) {
//    R18cell18.setCellValue(record.getR18_pula_equivalent().doubleValue());
//    R18cell18.setCellStyle(numberStyle);
//} else {
//    R18cell18.setCellValue("");
//    R18cell18.setCellStyle(textStyle);
//}
//// R18 Col S
//Cell R18cell19 = row.createCell(19);
//if (record.getR18_avg_pula_equivalent() != null) {
//    R18cell19.setCellValue(record.getR18_avg_pula_equivalent().doubleValue());
//    R18cell18.setCellStyle(numberStyle);
//} else {
//    R18cell19.setCellValue("");
//    R18cell19.setCellStyle(textStyle);
//}
//
////Entity 2
//// R28 Col B
//row = sheet.getRow(27);
//Cell R28cell1 = row.createCell(1);
//if (record.getR28_import() != null) {
//    R28cell1.setCellValue(record.getR28_import().doubleValue());
//    R28cell1.setCellStyle(numberStyle);
//} else {
//    R28cell1.setCellValue("");
//    R28cell1.setCellStyle(textStyle);
//}
//// R28 Col C
//Cell R28cell2 = row.createCell(2);
//if (record.getR28_investment () != null) {
//    R28cell2.setCellValue(record.getR28_investment().doubleValue());
//    R28cell2.setCellStyle(numberStyle);
//} else {
//    R28cell2.setCellValue("");
//    R28cell2.setCellStyle(textStyle);
//}
//// R28 Col D
//Cell R28cell3 = row.createCell(3);
//if (record.getR28_other () != null) {
//    R28cell3.setCellValue(record.getR28_other().doubleValue());
//    R28cell3.setCellStyle(numberStyle);
//} else {
//    R28cell3.setCellValue("");
//    R28cell3.setCellStyle(textStyle);
//}
//// R29 Col B
//row = sheet.getRow(28);
//Cell R29cell1 = row.createCell(1);
//if (record.getR29_import() != null) {
//    R29cell1.setCellValue(record.getR29_import().doubleValue());
//    R29cell1.setCellStyle(numberStyle);
//} else {
//    R29cell1.setCellValue("");
//    R29cell1.setCellStyle(textStyle);
//}
//// R29 Col C
//Cell R29cell2 = row.createCell(2);
//if (record.getR29_investment () != null) {
//    R29cell2.setCellValue(record.getR29_investment().doubleValue());
//    R29cell2.setCellStyle(numberStyle);
//} else {
//    R29cell2.setCellValue("");
//    R29cell2.setCellStyle(textStyle);
//}
//// R29 Col D
//Cell R29cell3 = row.createCell(3);
//if (record.getR29_other () != null) {
//    R29cell3.setCellValue(record.getR29_other().doubleValue());
//    R29cell3.setCellStyle(numberStyle);
//} else {
//    R29cell3.setCellValue("");
//    R29cell3.setCellStyle(textStyle);
//}
//
//// R30 Col B
//row = sheet.getRow(29);
//Cell R30cell1 = row.createCell(1);
//if (record.getR30_import() != null) {
//    R30cell1.setCellValue(record.getR30_import().doubleValue());
//    R30cell1.setCellStyle(numberStyle);
//} else {
//    R30cell1.setCellValue("");
//    R30cell1.setCellStyle(textStyle);
//}
//// R30 Col C
//Cell R30cell2 = row.createCell(2);
//if (record.getR30_investment () != null) {
//    R30cell2.setCellValue(record.getR30_investment().doubleValue());
//    R30cell2.setCellStyle(numberStyle);
//} else {
//    R30cell2.setCellValue("");
//    R30cell2.setCellStyle(textStyle);
//}
//// R30 Col D
//Cell R30cell3 = row.createCell(3);
//if (record.getR30_other () != null) {
//    R30cell3.setCellValue(record.getR30_other().doubleValue());
//    R30cell3.setCellStyle(numberStyle);
//} else {
//    R30cell3.setCellValue("");
//    R30cell3.setCellStyle(textStyle);
//}
//// R31 Col B
//row = sheet.getRow(30);
//Cell R31cell1 = row.createCell(1);
//if (record.getR31_import() != null) {
//    R31cell1.setCellValue(record.getR31_import().doubleValue());
//    R31cell1.setCellStyle(numberStyle);
//} else {
//    R31cell1.setCellValue("");
//    R31cell1.setCellStyle(textStyle);
//}
//// R31 Col C
//Cell R31cell2 = row.createCell(2);
//if (record.getR31_investment () != null) {
//    R31cell2.setCellValue(record.getR31_investment().doubleValue());
//    R31cell2.setCellStyle(numberStyle);
//} else {
//    R31cell2.setCellValue("");
//    R31cell2.setCellStyle(textStyle);
//}
//// R31 Col D
//Cell R31cell3 = row.createCell(3);
//if (record.getR31_other () != null) {
//    R31cell3.setCellValue(record.getR31_other().doubleValue());
//    R31cell3.setCellStyle(numberStyle);
//} else {
//    R31cell3.setCellValue("");
//    R31cell3.setCellStyle(textStyle);
//}
//// R32 Col B
//row = sheet.getRow(31);
//Cell R32cell1 = row.createCell(1);
//if (record.getR32_import() != null) {
//    R32cell1.setCellValue(record.getR32_import().doubleValue());
//    R32cell1.setCellStyle(numberStyle);
//} else {
//    R32cell1.setCellValue("");
//    R32cell1.setCellStyle(textStyle);
//}
//// R32 Col C
//Cell R32cell2 = row.createCell(2);
//if (record.getR32_investment () != null) {
//    R32cell2.setCellValue(record.getR32_investment().doubleValue());
//    R32cell2.setCellStyle(numberStyle);
//} else {
//    R32cell2.setCellValue("");
//    R32cell2.setCellStyle(textStyle);
//}
//// R32 Col D
//Cell R32cell3 = row.createCell(3);
//if (record.getR32_other () != null) {
//    R32cell3.setCellValue(record.getR32_other().doubleValue());
//    R32cell3.setCellStyle(numberStyle);
//} else {
//    R32cell3.setCellValue("");
//    R32cell3.setCellStyle(textStyle);
//}
//// R33 Col B
//row = sheet.getRow(32);
//Cell R33cell1 = row.createCell(1);
//if (record.getR33_import() != null) {
//    R33cell1.setCellValue(record.getR33_import().doubleValue());
//    R33cell1.setCellStyle(numberStyle);
//} else {
//    R33cell1.setCellValue("");
//    R33cell1.setCellStyle(textStyle);
//}
//// R33 Col C
//Cell R33cell2 = row.createCell(2);
//if (record.getR33_investment () != null) {
//    R33cell2.setCellValue(record.getR33_investment().doubleValue());
//    R33cell2.setCellStyle(numberStyle);
//} else {
//    R33cell2.setCellValue("");
//    R33cell2.setCellStyle(textStyle);
//}
//// R33 Col D
//Cell R33cell3 = row.createCell(3);
//if (record.getR33_other () != null) {
//    R33cell3.setCellValue(record.getR33_other().doubleValue());
//    R33cell3.setCellStyle(numberStyle);
//} else {
//    R33cell3.setCellValue("");
//    R33cell3.setCellStyle(textStyle);
//}
//
////Entity 3
//
//row = sheet.getRow(27);
//Cell R28cell1e3 = row.createCell(8);
//if (record.getR28_residents () != null) {
//    R28cell1e3.setCellValue(record.getR28_residents().doubleValue());
//    R28cell1e3.setCellStyle(numberStyle);
//} else {
//    R28cell1e3.setCellValue("");
//    R28cell1e3.setCellStyle(textStyle);
//}
//// R28 Col C
//Cell R28cell2e3 = row.createCell(9);
//if (record.getR28_non_residents () != null) {
//    R28cell2e3.setCellValue(record.getR28_non_residents().doubleValue());
//    R28cell2e3.setCellStyle(numberStyle);
//} else {
//    R28cell2e3.setCellValue("");
//    R28cell2e3.setCellStyle(textStyle);
//}
//// R29 Col B
//row = sheet.getRow(28);
//Cell R29cell1e3 = row.createCell(8);
//if (record.getR29_residents () != null) {
//    R29cell1e3.setCellValue(record.getR29_residents().doubleValue());
//    R29cell1e3.setCellStyle(numberStyle);
//} else {
//    R29cell1e3.setCellValue("");
//    R29cell1e3.setCellStyle(textStyle);
//}
//// R29 Col C
//Cell R29cell2e3 = row.createCell(9);
//if (record.getR29_non_residents () != null) {
//    R29cell2e3.setCellValue(record.getR29_non_residents().doubleValue());
//    R29cell2e3.setCellStyle(numberStyle);
//} else {
//    R29cell2e3.setCellValue("");
//    R29cell2e3.setCellStyle(textStyle);
//}
//// R30 Col B
//row = sheet.getRow(29);
//Cell R30cell1e3 = row.createCell(8);
//if (record.getR30_residents () != null) {
//    R30cell1e3.setCellValue(record.getR30_residents().doubleValue());
//    R30cell1e3.setCellStyle(numberStyle);
//} else {
//    R30cell1e3.setCellValue("");
//    R30cell1e3.setCellStyle(textStyle);
//}
//// R30 Col C
//Cell R30cell2e3 = row.createCell(9);
//if (record.getR30_non_residents () != null) {
//    R30cell2e3.setCellValue(record.getR30_non_residents().doubleValue());
//    R30cell2e3.setCellStyle(numberStyle);
//} else {
//    R30cell2e3.setCellValue("");
//    R30cell2e3.setCellStyle(textStyle);
//}
//// R31 Col B
//row = sheet.getRow(30);
//Cell R31cell1e3 = row.createCell(8);
//if (record.getR31_residents () != null) {
//    R31cell1e3.setCellValue(record.getR31_residents().doubleValue());
//    R31cell1e3.setCellStyle(numberStyle);
//} else {
//    R31cell1e3.setCellValue("");
//    R31cell1e3.setCellStyle(textStyle);
//}
//// R31 Col C
//Cell R31cell2e3 = row.createCell(9);
//if (record.getR31_non_residents () != null) {
//    R31cell2e3.setCellValue(record.getR31_non_residents().doubleValue());
//    R31cell2e3.setCellStyle(numberStyle);
//} else {
//    R31cell2e3.setCellValue("");
//    R31cell2e3.setCellStyle(textStyle);
//}
//
//// R32 Col B
//row = sheet.getRow(31);
//Cell R32cell1e3 = row.createCell(8);
//if (record.getR32_residents () != null) {
//    R32cell1e3.setCellValue(record.getR32_residents().doubleValue());
//    R32cell1e3.setCellStyle(numberStyle);
//} else {
//    R32cell1e3.setCellValue("");
//    R32cell1e3.setCellStyle(textStyle);
//}
//// R32 Col C
//Cell R32cell2e3 = row.createCell(9);
//if (record.getR32_non_residents () != null) {
//    R32cell2e3.setCellValue(record.getR32_non_residents().doubleValue());
//    R32cell2e3.setCellStyle(numberStyle);
//} else {
//    R32cell2e3.setCellValue("");
//    R32cell2e3.setCellStyle(textStyle);
//}
//// R33 Col B
//row = sheet.getRow(32);
//Cell R33cell1e3 = row.createCell(8);
//if (record.getR33_residents () != null) {
//    R33cell1e3.setCellValue(record.getR33_residents().doubleValue());
//    R33cell1e3.setCellStyle(numberStyle);
//} else {
//    R33cell1e3.setCellValue("");
//    R33cell1e3.setCellStyle(textStyle);
//}
//// R33 Col C
//Cell R33cell2e3 = row.createCell(9);
//if (record.getR33_non_residents () != null) {
//    R33cell2e3.setCellValue(record.getR33_non_residents().doubleValue());
//    R33cell2e3.setCellStyle(numberStyle);
//} else {
//    R33cell2e3.setCellValue("");
//    R33cell2e3.setCellStyle(textStyle);
//}	
//
//
//
//				}
//				workbook.setForceFormulaRecalculation(true);
//			} else {
//
//			}
//
//			// Write the final workbook content to the in-memory stream.
//			workbook.write(out);
//
//			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());
//
//			return out.toByteArray();
//		}
//	}

	// ------------------------------
	// SAVE OR UPDATE SUMMARY ENTITY
	// ------------------------------
	private void saveSummaryEntity(M_DEP3_Summary_Entity entity) {
		String sql = "UPDATE BRRS_M_DEP3_SUMMARYTABLE SET r11_foreign_curr_acc_by_curr = ?, r11_ex_rate_buy = ?, r11_ex_rate_mid = ?, r11_ex_rate_sell = ?, r11_current = ?, r11_call = ?, r11_savings = ?, r11_notice_0to31 = ?, r11_notice_32to88 = ?, r11_fix_depo_91_day_depo = ?, r11_fix_depo_1to2 = ?, r11_fix_depo_4to6 = ?, r11_fix_depo_7to12 = ?, r11_fix_depo_13to18 = ?, r11_fix_depo_19to24 = ?, r11_fix_depo_over24 = ?, r11_cer_of_depo = ?, r11_total = ?, r11_pula_equivalent = ?, r11_avg_pula_equivalent = ?, r12_foreign_curr_acc_by_curr = ?, r12_ex_rate_buy = ?, r12_ex_rate_mid = ?, r12_ex_rate_sell = ?, r12_current = ?, r12_call = ?, r12_savings = ?, r12_notice_0to31 = ?, r12_notice_32to88 = ?, r12_fix_depo_91_day_depo = ?, r12_fix_depo_1to2 = ?, r12_fix_depo_4to6 = ?, r12_fix_depo_7to12 = ?, r12_fix_depo_13to18 = ?, r12_fix_depo_19to24 = ?, r12_fix_depo_over24 = ?, r12_cer_of_depo = ?, r12_total = ?, r12_pula_equivalent = ?, r12_avg_pula_equivalent = ?, r13_foreign_curr_acc_by_curr = ?, r13_ex_rate_buy = ?, r13_ex_rate_mid = ?, r13_ex_rate_sell = ?, r13_current = ?, r13_call = ?, r13_savings = ?, r13_notice_0to31 = ?, r13_notice_32to88 = ?, r13_fix_depo_91_day_depo = ?, r13_fix_depo_1to2 = ?, r13_fix_depo_4to6 = ?, r13_fix_depo_7to12 = ?, r13_fix_depo_13to18 = ?, r13_fix_depo_19to24 = ?, r13_fix_depo_over24 = ?, r13_cer_of_depo = ?, r13_total = ?, r13_pula_equivalent = ?, r13_avg_pula_equivalent = ?, r14_foreign_curr_acc_by_curr = ?, r14_ex_rate_buy = ?, r14_ex_rate_mid = ?, r14_ex_rate_sell = ?, r14_current = ?, r14_call = ?, r14_savings = ?, r14_notice_0to31 = ?, r14_notice_32to88 = ?, r14_fix_depo_91_day_depo = ?, r14_fix_depo_1to2 = ?, r14_fix_depo_4to6 = ?, r14_fix_depo_7to12 = ?, r14_fix_depo_13to18 = ?, r14_fix_depo_19to24 = ?, r14_fix_depo_over24 = ?, r14_cer_of_depo = ?, r14_total = ?, r14_pula_equivalent = ?, r14_avg_pula_equivalent = ?, r15_foreign_curr_acc_by_curr = ?, r15_ex_rate_buy = ?, r15_ex_rate_mid = ?, r15_ex_rate_sell = ?, r15_current = ?, r15_call = ?, r15_savings = ?, r15_notice_0to31 = ?, r15_notice_32to88 = ?, r15_fix_depo_91_day_depo = ?, r15_fix_depo_1to2 = ?, r15_fix_depo_4to6 = ?, r15_fix_depo_7to12 = ?, r15_fix_depo_13to18 = ?, r15_fix_depo_19to24 = ?, r15_fix_depo_over24 = ?, r15_cer_of_depo = ?, r15_total = ?, r15_pula_equivalent = ?, r15_avg_pula_equivalent = ?, r16_foreign_curr_acc_by_curr = ?, r16_ex_rate_buy = ?, r16_ex_rate_mid = ?, r16_ex_rate_sell = ?, r16_current = ?, r16_call = ?, r16_savings = ?, r16_notice_0to31 = ?, r16_notice_32to88 = ?, r16_fix_depo_91_day_depo = ?, r16_fix_depo_1to2 = ?, r16_fix_depo_4to6 = ?, r16_fix_depo_7to12 = ?, r16_fix_depo_13to18 = ?, r16_fix_depo_19to24 = ?, r16_fix_depo_over24 = ?, r16_cer_of_depo = ?, r16_total = ?, r16_pula_equivalent = ?, r16_avg_pula_equivalent = ?, r17_foreign_curr_acc_by_curr = ?, r17_ex_rate_buy = ?, r17_ex_rate_mid = ?, r17_ex_rate_sell = ?, r17_current = ?, r17_call = ?, r17_savings = ?, r17_notice_0to31 = ?, r17_notice_32to88 = ?, r17_fix_depo_91_day_depo = ?, r17_fix_depo_1to2 = ?, r17_fix_depo_4to6 = ?, r17_fix_depo_7to12 = ?, r17_fix_depo_13to18 = ?, r17_fix_depo_19to24 = ?, r17_fix_depo_over24 = ?, r17_cer_of_depo = ?, r17_total = ?, r17_pula_equivalent = ?, r17_avg_pula_equivalent = ?, r18_foreign_curr_acc_by_curr = ?, r18_ex_rate_buy = ?, r18_ex_rate_mid = ?, r18_ex_rate_sell = ?, r18_current = ?, r18_call = ?, r18_savings = ?, r18_notice_0to31 = ?, r18_notice_32to88 = ?, r18_fix_depo_91_day_depo = ?, r18_fix_depo_1to2 = ?, r18_fix_depo_4to6 = ?, r18_fix_depo_7to12 = ?, r18_fix_depo_13to18 = ?, r18_fix_depo_19to24 = ?, r18_fix_depo_over24 = ?, r18_cer_of_depo = ?, r18_total = ?, r18_pula_equivalent = ?, r18_avg_pula_equivalent = ?, r28_import = ?, r28_investment = ?, r28_other = ?, r29_import = ?, r29_investment = ?, r29_other = ?, r30_import = ?, r30_investment = ?, r30_other = ?, r31_import = ?, r31_investment = ?, r31_other = ?, r32_import = ?, r32_investment = ?, r32_other = ?, r33_import = ?, r33_investment = ?, r33_other = ?, r34_import = ?, r34_investment = ?, r34_other = ?, r28_residents = ?, r28_non_residents = ?, r29_residents = ?, r29_non_residents = ?, r30_residents = ?, r30_non_residents = ?, r31_residents = ?, r31_non_residents = ?, r32_residents = ?, r32_non_residents = ?, r33_residents = ?, r33_non_residents = ?, r34_residents = ?, r34_non_residents = ?, REPORT_VERSION = ?, report_frequency = ?, report_code = ?, report_desc = ?, entity_flg = ?, modify_flg = ?, del_flg = ? WHERE REPORT_DATE = ?";
		jdbcTemplate.update(sql, entity.getR11_foreign_curr_acc_by_curr(), entity.getR11_ex_rate_buy(),
				entity.getR11_ex_rate_mid(), entity.getR11_ex_rate_sell(), entity.getR11_current(),
				entity.getR11_call(), entity.getR11_savings(), entity.getR11_notice_0to31(),
				entity.getR11_notice_32to88(), entity.getR11_fix_depo_91_day_depo(), entity.getR11_fix_depo_1to2(),
				entity.getR11_fix_depo_4to6(), entity.getR11_fix_depo_7to12(), entity.getR11_fix_depo_13to18(),
				entity.getR11_fix_depo_19to24(), entity.getR11_fix_depo_over24(), entity.getR11_cer_of_depo(),
				entity.getR11_total(), entity.getR11_pula_equivalent(), entity.getR11_avg_pula_equivalent(),
				entity.getR12_foreign_curr_acc_by_curr(), entity.getR12_ex_rate_buy(), entity.getR12_ex_rate_mid(),
				entity.getR12_ex_rate_sell(), entity.getR12_current(), entity.getR12_call(), entity.getR12_savings(),
				entity.getR12_notice_0to31(), entity.getR12_notice_32to88(), entity.getR12_fix_depo_91_day_depo(),
				entity.getR12_fix_depo_1to2(), entity.getR12_fix_depo_4to6(), entity.getR12_fix_depo_7to12(),
				entity.getR12_fix_depo_13to18(), entity.getR12_fix_depo_19to24(), entity.getR12_fix_depo_over24(),
				entity.getR12_cer_of_depo(), entity.getR12_total(), entity.getR12_pula_equivalent(),
				entity.getR12_avg_pula_equivalent(), entity.getR13_foreign_curr_acc_by_curr(),
				entity.getR13_ex_rate_buy(), entity.getR13_ex_rate_mid(), entity.getR13_ex_rate_sell(),
				entity.getR13_current(), entity.getR13_call(), entity.getR13_savings(), entity.getR13_notice_0to31(),
				entity.getR13_notice_32to88(), entity.getR13_fix_depo_91_day_depo(), entity.getR13_fix_depo_1to2(),
				entity.getR13_fix_depo_4to6(), entity.getR13_fix_depo_7to12(), entity.getR13_fix_depo_13to18(),
				entity.getR13_fix_depo_19to24(), entity.getR13_fix_depo_over24(), entity.getR13_cer_of_depo(),
				entity.getR13_total(), entity.getR13_pula_equivalent(), entity.getR13_avg_pula_equivalent(),
				entity.getR14_foreign_curr_acc_by_curr(), entity.getR14_ex_rate_buy(), entity.getR14_ex_rate_mid(),
				entity.getR14_ex_rate_sell(), entity.getR14_current(), entity.getR14_call(), entity.getR14_savings(),
				entity.getR14_notice_0to31(), entity.getR14_notice_32to88(), entity.getR14_fix_depo_91_day_depo(),
				entity.getR14_fix_depo_1to2(), entity.getR14_fix_depo_4to6(), entity.getR14_fix_depo_7to12(),
				entity.getR14_fix_depo_13to18(), entity.getR14_fix_depo_19to24(), entity.getR14_fix_depo_over24(),
				entity.getR14_cer_of_depo(), entity.getR14_total(), entity.getR14_pula_equivalent(),
				entity.getR14_avg_pula_equivalent(), entity.getR15_foreign_curr_acc_by_curr(),
				entity.getR15_ex_rate_buy(), entity.getR15_ex_rate_mid(), entity.getR15_ex_rate_sell(),
				entity.getR15_current(), entity.getR15_call(), entity.getR15_savings(), entity.getR15_notice_0to31(),
				entity.getR15_notice_32to88(), entity.getR15_fix_depo_91_day_depo(), entity.getR15_fix_depo_1to2(),
				entity.getR15_fix_depo_4to6(), entity.getR15_fix_depo_7to12(), entity.getR15_fix_depo_13to18(),
				entity.getR15_fix_depo_19to24(), entity.getR15_fix_depo_over24(), entity.getR15_cer_of_depo(),
				entity.getR15_total(), entity.getR15_pula_equivalent(), entity.getR15_avg_pula_equivalent(),
				entity.getR16_foreign_curr_acc_by_curr(), entity.getR16_ex_rate_buy(), entity.getR16_ex_rate_mid(),
				entity.getR16_ex_rate_sell(), entity.getR16_current(), entity.getR16_call(), entity.getR16_savings(),
				entity.getR16_notice_0to31(), entity.getR16_notice_32to88(), entity.getR16_fix_depo_91_day_depo(),
				entity.getR16_fix_depo_1to2(), entity.getR16_fix_depo_4to6(), entity.getR16_fix_depo_7to12(),
				entity.getR16_fix_depo_13to18(), entity.getR16_fix_depo_19to24(), entity.getR16_fix_depo_over24(),
				entity.getR16_cer_of_depo(), entity.getR16_total(), entity.getR16_pula_equivalent(),
				entity.getR16_avg_pula_equivalent(), entity.getR17_foreign_curr_acc_by_curr(),
				entity.getR17_ex_rate_buy(), entity.getR17_ex_rate_mid(), entity.getR17_ex_rate_sell(),
				entity.getR17_current(), entity.getR17_call(), entity.getR17_savings(), entity.getR17_notice_0to31(),
				entity.getR17_notice_32to88(), entity.getR17_fix_depo_91_day_depo(), entity.getR17_fix_depo_1to2(),
				entity.getR17_fix_depo_4to6(), entity.getR17_fix_depo_7to12(), entity.getR17_fix_depo_13to18(),
				entity.getR17_fix_depo_19to24(), entity.getR17_fix_depo_over24(), entity.getR17_cer_of_depo(),
				entity.getR17_total(), entity.getR17_pula_equivalent(), entity.getR17_avg_pula_equivalent(),
				entity.getR18_foreign_curr_acc_by_curr(), entity.getR18_ex_rate_buy(), entity.getR18_ex_rate_mid(),
				entity.getR18_ex_rate_sell(), entity.getR18_current(), entity.getR18_call(), entity.getR18_savings(),
				entity.getR18_notice_0to31(), entity.getR18_notice_32to88(), entity.getR18_fix_depo_91_day_depo(),
				entity.getR18_fix_depo_1to2(), entity.getR18_fix_depo_4to6(), entity.getR18_fix_depo_7to12(),
				entity.getR18_fix_depo_13to18(), entity.getR18_fix_depo_19to24(), entity.getR18_fix_depo_over24(),
				entity.getR18_cer_of_depo(), entity.getR18_total(), entity.getR18_pula_equivalent(),
				entity.getR18_avg_pula_equivalent(), entity.getR28_import(), entity.getR28_investment(),
				entity.getR28_other(), entity.getR29_import(), entity.getR29_investment(), entity.getR29_other(),
				entity.getR30_import(), entity.getR30_investment(), entity.getR30_other(), entity.getR31_import(),
				entity.getR31_investment(), entity.getR31_other(), entity.getR32_import(), entity.getR32_investment(),
				entity.getR32_other(), entity.getR33_import(), entity.getR33_investment(), entity.getR33_other(),
				entity.getR34_import(), entity.getR34_investment(), entity.getR34_other(), entity.getR28_residents(),
				entity.getR28_non_residents(), entity.getR29_residents(), entity.getR29_non_residents(),
				entity.getR30_residents(), entity.getR30_non_residents(), entity.getR31_residents(),
				entity.getR31_non_residents(), entity.getR32_residents(), entity.getR32_non_residents(),
				entity.getR33_residents(), entity.getR33_non_residents(), entity.getR34_residents(),
				entity.getR34_non_residents(), entity.getReportVersion(), entity.getReport_frequency(),
				entity.getReport_code(), entity.getReport_desc(), entity.getEntity_flg(), entity.getModify_flg(),
				entity.getDel_flg(), entity.getReportDate());
	}

	/* ENTITIES */

	// ------------------------------
	// COMPOSITE PRIMARY KEY FOR M_DEP3 ENTITIES
	// ------------------------------
	public static class M_DEP3_PK implements Serializable {

		private Date reportDate;
		private BigDecimal reportVersion;

		// default constructor
		public M_DEP3_PK() {
		}

		// parameterized constructor
		public M_DEP3_PK(Date reportDate, BigDecimal reportVersion) {
			this.reportDate = reportDate;
			this.reportVersion = reportVersion;
		}

		// equals and hashCode
		@Override
		public boolean equals(Object o) {
			if (this == o)
				return true;
			if (!(o instanceof M_DEP3_PK))
				return false;
			M_DEP3_PK that = (M_DEP3_PK) o;
			return Objects.equals(reportDate, that.reportDate) && Objects.equals(reportVersion, that.reportVersion);
		}

		@Override
		public int hashCode() {
			return Objects.hash(reportDate, reportVersion);
		}

		// getters & setters
		public Date getReportDate() {
			return reportDate;
		}

		public void setReportDate(Date reportDate) {
			this.reportDate = reportDate;
		}

		public BigDecimal getReportVersion() {
			return reportVersion;
		}

		public void setReportVersion(BigDecimal reportVersion) {
			this.reportVersion = reportVersion;
		}

	}

	// ------------------------------
	// ENTITY: BRRS_M_DEP3_SUMMARYTABLE
	// ------------------------------
	public static class M_DEP3_Summary_Entity {

		private String r11_foreign_curr_acc_by_curr;
		private BigDecimal r11_ex_rate_buy;
		private BigDecimal r11_ex_rate_mid;
		private BigDecimal r11_ex_rate_sell;
		private BigDecimal r11_current;
		private BigDecimal r11_call;
		private BigDecimal r11_savings;
		private BigDecimal r11_notice_0to31;
		private BigDecimal r11_notice_32to88;
		private BigDecimal r11_fix_depo_91_day_depo;
		private BigDecimal r11_fix_depo_1to2;
		private BigDecimal r11_fix_depo_4to6;
		private BigDecimal r11_fix_depo_7to12;
		private BigDecimal r11_fix_depo_13to18;
		private BigDecimal r11_fix_depo_19to24;
		private BigDecimal r11_fix_depo_over24;
		private BigDecimal r11_cer_of_depo;
		private BigDecimal r11_total;
		private BigDecimal r11_pula_equivalent;
		private BigDecimal r11_avg_pula_equivalent;

		private String r12_foreign_curr_acc_by_curr;
		private BigDecimal r12_ex_rate_buy;
		private BigDecimal r12_ex_rate_mid;
		private BigDecimal r12_ex_rate_sell;
		private BigDecimal r12_current;
		private BigDecimal r12_call;
		private BigDecimal r12_savings;
		private BigDecimal r12_notice_0to31;
		private BigDecimal r12_notice_32to88;
		private BigDecimal r12_fix_depo_91_day_depo;
		private BigDecimal r12_fix_depo_1to2;
		private BigDecimal r12_fix_depo_4to6;
		private BigDecimal r12_fix_depo_7to12;
		private BigDecimal r12_fix_depo_13to18;
		private BigDecimal r12_fix_depo_19to24;
		private BigDecimal r12_fix_depo_over24;
		private BigDecimal r12_cer_of_depo;
		private BigDecimal r12_total;
		private BigDecimal r12_pula_equivalent;
		private BigDecimal r12_avg_pula_equivalent;

		private String r13_foreign_curr_acc_by_curr;
		private BigDecimal r13_ex_rate_buy;
		private BigDecimal r13_ex_rate_mid;
		private BigDecimal r13_ex_rate_sell;
		private BigDecimal r13_current;
		private BigDecimal r13_call;
		private BigDecimal r13_savings;
		private BigDecimal r13_notice_0to31;
		private BigDecimal r13_notice_32to88;
		private BigDecimal r13_fix_depo_91_day_depo;
		private BigDecimal r13_fix_depo_1to2;
		private BigDecimal r13_fix_depo_4to6;
		private BigDecimal r13_fix_depo_7to12;
		private BigDecimal r13_fix_depo_13to18;
		private BigDecimal r13_fix_depo_19to24;
		private BigDecimal r13_fix_depo_over24;
		private BigDecimal r13_cer_of_depo;
		private BigDecimal r13_total;
		private BigDecimal r13_pula_equivalent;
		private BigDecimal r13_avg_pula_equivalent;

		private String r14_foreign_curr_acc_by_curr;
		private BigDecimal r14_ex_rate_buy;
		private BigDecimal r14_ex_rate_mid;
		private BigDecimal r14_ex_rate_sell;
		private BigDecimal r14_current;
		private BigDecimal r14_call;
		private BigDecimal r14_savings;
		private BigDecimal r14_notice_0to31;
		private BigDecimal r14_notice_32to88;
		private BigDecimal r14_fix_depo_91_day_depo;
		private BigDecimal r14_fix_depo_1to2;
		private BigDecimal r14_fix_depo_4to6;
		private BigDecimal r14_fix_depo_7to12;
		private BigDecimal r14_fix_depo_13to18;
		private BigDecimal r14_fix_depo_19to24;
		private BigDecimal r14_fix_depo_over24;
		private BigDecimal r14_cer_of_depo;
		private BigDecimal r14_total;
		private BigDecimal r14_pula_equivalent;
		private BigDecimal r14_avg_pula_equivalent;

		private String r15_foreign_curr_acc_by_curr;
		private BigDecimal r15_ex_rate_buy;
		private BigDecimal r15_ex_rate_mid;
		private BigDecimal r15_ex_rate_sell;
		private BigDecimal r15_current;
		private BigDecimal r15_call;
		private BigDecimal r15_savings;
		private BigDecimal r15_notice_0to31;
		private BigDecimal r15_notice_32to88;
		private BigDecimal r15_fix_depo_91_day_depo;
		private BigDecimal r15_fix_depo_1to2;
		private BigDecimal r15_fix_depo_4to6;
		private BigDecimal r15_fix_depo_7to12;
		private BigDecimal r15_fix_depo_13to18;
		private BigDecimal r15_fix_depo_19to24;
		private BigDecimal r15_fix_depo_over24;
		private BigDecimal r15_cer_of_depo;
		private BigDecimal r15_total;
		private BigDecimal r15_pula_equivalent;
		private BigDecimal r15_avg_pula_equivalent;

		private String r16_foreign_curr_acc_by_curr;
		private BigDecimal r16_ex_rate_buy;
		private BigDecimal r16_ex_rate_mid;
		private BigDecimal r16_ex_rate_sell;
		private BigDecimal r16_current;
		private BigDecimal r16_call;
		private BigDecimal r16_savings;
		private BigDecimal r16_notice_0to31;
		private BigDecimal r16_notice_32to88;
		private BigDecimal r16_fix_depo_91_day_depo;
		private BigDecimal r16_fix_depo_1to2;
		private BigDecimal r16_fix_depo_4to6;
		private BigDecimal r16_fix_depo_7to12;
		private BigDecimal r16_fix_depo_13to18;
		private BigDecimal r16_fix_depo_19to24;
		private BigDecimal r16_fix_depo_over24;
		private BigDecimal r16_cer_of_depo;
		private BigDecimal r16_total;
		private BigDecimal r16_pula_equivalent;
		private BigDecimal r16_avg_pula_equivalent;

		private String r17_foreign_curr_acc_by_curr;
		private BigDecimal r17_ex_rate_buy;
		private BigDecimal r17_ex_rate_mid;
		private BigDecimal r17_ex_rate_sell;
		private BigDecimal r17_current;
		private BigDecimal r17_call;
		private BigDecimal r17_savings;
		private BigDecimal r17_notice_0to31;
		private BigDecimal r17_notice_32to88;
		private BigDecimal r17_fix_depo_91_day_depo;
		private BigDecimal r17_fix_depo_1to2;
		private BigDecimal r17_fix_depo_4to6;
		private BigDecimal r17_fix_depo_7to12;
		private BigDecimal r17_fix_depo_13to18;
		private BigDecimal r17_fix_depo_19to24;
		private BigDecimal r17_fix_depo_over24;
		private BigDecimal r17_cer_of_depo;
		private BigDecimal r17_total;
		private BigDecimal r17_pula_equivalent;
		private BigDecimal r17_avg_pula_equivalent;

		private String r18_foreign_curr_acc_by_curr;
		private BigDecimal r18_ex_rate_buy;
		private BigDecimal r18_ex_rate_mid;
		private BigDecimal r18_ex_rate_sell;
		private BigDecimal r18_current;
		private BigDecimal r18_call;
		private BigDecimal r18_savings;
		private BigDecimal r18_notice_0to31;
		private BigDecimal r18_notice_32to88;
		private BigDecimal r18_fix_depo_91_day_depo;
		private BigDecimal r18_fix_depo_1to2;
		private BigDecimal r18_fix_depo_4to6;
		private BigDecimal r18_fix_depo_7to12;
		private BigDecimal r18_fix_depo_13to18;
		private BigDecimal r18_fix_depo_19to24;
		private BigDecimal r18_fix_depo_over24;
		private BigDecimal r18_cer_of_depo;
		private BigDecimal r18_total;
		private BigDecimal r18_pula_equivalent;
		private BigDecimal r18_avg_pula_equivalent;

		private BigDecimal r28_import;
		private BigDecimal r28_investment;
		private BigDecimal r28_other;

		private BigDecimal r29_import;
		private BigDecimal r29_investment;
		private BigDecimal r29_other;

		private BigDecimal r30_import;
		private BigDecimal r30_investment;
		private BigDecimal r30_other;

		private BigDecimal r31_import;
		private BigDecimal r31_investment;
		private BigDecimal r31_other;

		private BigDecimal r32_import;
		private BigDecimal r32_investment;
		private BigDecimal r32_other;

		private BigDecimal r33_import;
		private BigDecimal r33_investment;
		private BigDecimal r33_other;

		private BigDecimal r34_import;
		private BigDecimal r34_investment;
		private BigDecimal r34_other;

		private BigDecimal r28_residents;
		private BigDecimal r28_non_residents;

		private BigDecimal r29_residents;
		private BigDecimal r29_non_residents;

		private BigDecimal r30_residents;
		private BigDecimal r30_non_residents;

		private BigDecimal r31_residents;
		private BigDecimal r31_non_residents;

		private BigDecimal r32_residents;
		private BigDecimal r32_non_residents;

		private BigDecimal r33_residents;
		private BigDecimal r33_non_residents;

		private BigDecimal r34_residents;
		private BigDecimal r34_non_residents;
		@Id
		@Temporal(TemporalType.DATE)
		@Column(name = "REPORT_DATE")
		private Date reportDate;

		@Column(name = "REPORT_VERSION")
		private BigDecimal reportVersion;

		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public M_DEP3_Summary_Entity() {
			super();

		}

		public String getR11_foreign_curr_acc_by_curr() {
			return r11_foreign_curr_acc_by_curr;
		}

		public void setR11_foreign_curr_acc_by_curr(String r11_foreign_curr_acc_by_curr) {
			this.r11_foreign_curr_acc_by_curr = r11_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR11_ex_rate_buy() {
			return r11_ex_rate_buy;
		}

		public void setR11_ex_rate_buy(BigDecimal r11_ex_rate_buy) {
			this.r11_ex_rate_buy = r11_ex_rate_buy;
		}

		public BigDecimal getR11_ex_rate_mid() {
			return r11_ex_rate_mid;
		}

		public void setR11_ex_rate_mid(BigDecimal r11_ex_rate_mid) {
			this.r11_ex_rate_mid = r11_ex_rate_mid;
		}

		public BigDecimal getR11_ex_rate_sell() {
			return r11_ex_rate_sell;
		}

		public void setR11_ex_rate_sell(BigDecimal r11_ex_rate_sell) {
			this.r11_ex_rate_sell = r11_ex_rate_sell;
		}

		public BigDecimal getR11_current() {
			return r11_current;
		}

		public void setR11_current(BigDecimal r11_current) {
			this.r11_current = r11_current;
		}

		public BigDecimal getR11_call() {
			return r11_call;
		}

		public void setR11_call(BigDecimal r11_call) {
			this.r11_call = r11_call;
		}

		public BigDecimal getR11_savings() {
			return r11_savings;
		}

		public void setR11_savings(BigDecimal r11_savings) {
			this.r11_savings = r11_savings;
		}

		public BigDecimal getR11_notice_0to31() {
			return r11_notice_0to31;
		}

		public void setR11_notice_0to31(BigDecimal r11_notice_0to31) {
			this.r11_notice_0to31 = r11_notice_0to31;
		}

		public BigDecimal getR11_notice_32to88() {
			return r11_notice_32to88;
		}

		public void setR11_notice_32to88(BigDecimal r11_notice_32to88) {
			this.r11_notice_32to88 = r11_notice_32to88;
		}

		public BigDecimal getR11_fix_depo_91_day_depo() {
			return r11_fix_depo_91_day_depo;
		}

		public void setR11_fix_depo_91_day_depo(BigDecimal r11_fix_depo_91_day_depo) {
			this.r11_fix_depo_91_day_depo = r11_fix_depo_91_day_depo;
		}

		public BigDecimal getR11_fix_depo_1to2() {
			return r11_fix_depo_1to2;
		}

		public void setR11_fix_depo_1to2(BigDecimal r11_fix_depo_1to2) {
			this.r11_fix_depo_1to2 = r11_fix_depo_1to2;
		}

		public BigDecimal getR11_fix_depo_4to6() {
			return r11_fix_depo_4to6;
		}

		public void setR11_fix_depo_4to6(BigDecimal r11_fix_depo_4to6) {
			this.r11_fix_depo_4to6 = r11_fix_depo_4to6;
		}

		public BigDecimal getR11_fix_depo_7to12() {
			return r11_fix_depo_7to12;
		}

		public void setR11_fix_depo_7to12(BigDecimal r11_fix_depo_7to12) {
			this.r11_fix_depo_7to12 = r11_fix_depo_7to12;
		}

		public BigDecimal getR11_fix_depo_13to18() {
			return r11_fix_depo_13to18;
		}

		public void setR11_fix_depo_13to18(BigDecimal r11_fix_depo_13to18) {
			this.r11_fix_depo_13to18 = r11_fix_depo_13to18;
		}

		public BigDecimal getR11_fix_depo_19to24() {
			return r11_fix_depo_19to24;
		}

		public void setR11_fix_depo_19to24(BigDecimal r11_fix_depo_19to24) {
			this.r11_fix_depo_19to24 = r11_fix_depo_19to24;
		}

		public BigDecimal getR11_fix_depo_over24() {
			return r11_fix_depo_over24;
		}

		public void setR11_fix_depo_over24(BigDecimal r11_fix_depo_over24) {
			this.r11_fix_depo_over24 = r11_fix_depo_over24;
		}

		public BigDecimal getR11_cer_of_depo() {
			return r11_cer_of_depo;
		}

		public void setR11_cer_of_depo(BigDecimal r11_cer_of_depo) {
			this.r11_cer_of_depo = r11_cer_of_depo;
		}

		public BigDecimal getR11_total() {
			return r11_total;
		}

		public void setR11_total(BigDecimal r11_total) {
			this.r11_total = r11_total;
		}

		public BigDecimal getR11_pula_equivalent() {
			return r11_pula_equivalent;
		}

		public void setR11_pula_equivalent(BigDecimal r11_pula_equivalent) {
			this.r11_pula_equivalent = r11_pula_equivalent;
		}

		public BigDecimal getR11_avg_pula_equivalent() {
			return r11_avg_pula_equivalent;
		}

		public void setR11_avg_pula_equivalent(BigDecimal r11_avg_pula_equivalent) {
			this.r11_avg_pula_equivalent = r11_avg_pula_equivalent;
		}

		public String getR12_foreign_curr_acc_by_curr() {
			return r12_foreign_curr_acc_by_curr;
		}

		public void setR12_foreign_curr_acc_by_curr(String r12_foreign_curr_acc_by_curr) {
			this.r12_foreign_curr_acc_by_curr = r12_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR12_ex_rate_buy() {
			return r12_ex_rate_buy;
		}

		public void setR12_ex_rate_buy(BigDecimal r12_ex_rate_buy) {
			this.r12_ex_rate_buy = r12_ex_rate_buy;
		}

		public BigDecimal getR12_ex_rate_mid() {
			return r12_ex_rate_mid;
		}

		public void setR12_ex_rate_mid(BigDecimal r12_ex_rate_mid) {
			this.r12_ex_rate_mid = r12_ex_rate_mid;
		}

		public BigDecimal getR12_ex_rate_sell() {
			return r12_ex_rate_sell;
		}

		public void setR12_ex_rate_sell(BigDecimal r12_ex_rate_sell) {
			this.r12_ex_rate_sell = r12_ex_rate_sell;
		}

		public BigDecimal getR12_current() {
			return r12_current;
		}

		public void setR12_current(BigDecimal r12_current) {
			this.r12_current = r12_current;
		}

		public BigDecimal getR12_call() {
			return r12_call;
		}

		public void setR12_call(BigDecimal r12_call) {
			this.r12_call = r12_call;
		}

		public BigDecimal getR12_savings() {
			return r12_savings;
		}

		public void setR12_savings(BigDecimal r12_savings) {
			this.r12_savings = r12_savings;
		}

		public BigDecimal getR12_notice_0to31() {
			return r12_notice_0to31;
		}

		public void setR12_notice_0to31(BigDecimal r12_notice_0to31) {
			this.r12_notice_0to31 = r12_notice_0to31;
		}

		public BigDecimal getR12_notice_32to88() {
			return r12_notice_32to88;
		}

		public void setR12_notice_32to88(BigDecimal r12_notice_32to88) {
			this.r12_notice_32to88 = r12_notice_32to88;
		}

		public BigDecimal getR12_fix_depo_91_day_depo() {
			return r12_fix_depo_91_day_depo;
		}

		public void setR12_fix_depo_91_day_depo(BigDecimal r12_fix_depo_91_day_depo) {
			this.r12_fix_depo_91_day_depo = r12_fix_depo_91_day_depo;
		}

		public BigDecimal getR12_fix_depo_1to2() {
			return r12_fix_depo_1to2;
		}

		public void setR12_fix_depo_1to2(BigDecimal r12_fix_depo_1to2) {
			this.r12_fix_depo_1to2 = r12_fix_depo_1to2;
		}

		public BigDecimal getR12_fix_depo_4to6() {
			return r12_fix_depo_4to6;
		}

		public void setR12_fix_depo_4to6(BigDecimal r12_fix_depo_4to6) {
			this.r12_fix_depo_4to6 = r12_fix_depo_4to6;
		}

		public BigDecimal getR12_fix_depo_7to12() {
			return r12_fix_depo_7to12;
		}

		public void setR12_fix_depo_7to12(BigDecimal r12_fix_depo_7to12) {
			this.r12_fix_depo_7to12 = r12_fix_depo_7to12;
		}

		public BigDecimal getR12_fix_depo_13to18() {
			return r12_fix_depo_13to18;
		}

		public void setR12_fix_depo_13to18(BigDecimal r12_fix_depo_13to18) {
			this.r12_fix_depo_13to18 = r12_fix_depo_13to18;
		}

		public BigDecimal getR12_fix_depo_19to24() {
			return r12_fix_depo_19to24;
		}

		public void setR12_fix_depo_19to24(BigDecimal r12_fix_depo_19to24) {
			this.r12_fix_depo_19to24 = r12_fix_depo_19to24;
		}

		public BigDecimal getR12_fix_depo_over24() {
			return r12_fix_depo_over24;
		}

		public void setR12_fix_depo_over24(BigDecimal r12_fix_depo_over24) {
			this.r12_fix_depo_over24 = r12_fix_depo_over24;
		}

		public BigDecimal getR12_cer_of_depo() {
			return r12_cer_of_depo;
		}

		public void setR12_cer_of_depo(BigDecimal r12_cer_of_depo) {
			this.r12_cer_of_depo = r12_cer_of_depo;
		}

		public BigDecimal getR12_total() {
			return r12_total;
		}

		public void setR12_total(BigDecimal r12_total) {
			this.r12_total = r12_total;
		}

		public BigDecimal getR12_pula_equivalent() {
			return r12_pula_equivalent;
		}

		public void setR12_pula_equivalent(BigDecimal r12_pula_equivalent) {
			this.r12_pula_equivalent = r12_pula_equivalent;
		}

		public BigDecimal getR12_avg_pula_equivalent() {
			return r12_avg_pula_equivalent;
		}

		public void setR12_avg_pula_equivalent(BigDecimal r12_avg_pula_equivalent) {
			this.r12_avg_pula_equivalent = r12_avg_pula_equivalent;
		}

		public String getR13_foreign_curr_acc_by_curr() {
			return r13_foreign_curr_acc_by_curr;
		}

		public void setR13_foreign_curr_acc_by_curr(String r13_foreign_curr_acc_by_curr) {
			this.r13_foreign_curr_acc_by_curr = r13_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR13_ex_rate_buy() {
			return r13_ex_rate_buy;
		}

		public void setR13_ex_rate_buy(BigDecimal r13_ex_rate_buy) {
			this.r13_ex_rate_buy = r13_ex_rate_buy;
		}

		public BigDecimal getR13_ex_rate_mid() {
			return r13_ex_rate_mid;
		}

		public void setR13_ex_rate_mid(BigDecimal r13_ex_rate_mid) {
			this.r13_ex_rate_mid = r13_ex_rate_mid;
		}

		public BigDecimal getR13_ex_rate_sell() {
			return r13_ex_rate_sell;
		}

		public void setR13_ex_rate_sell(BigDecimal r13_ex_rate_sell) {
			this.r13_ex_rate_sell = r13_ex_rate_sell;
		}

		public BigDecimal getR13_current() {
			return r13_current;
		}

		public void setR13_current(BigDecimal r13_current) {
			this.r13_current = r13_current;
		}

		public BigDecimal getR13_call() {
			return r13_call;
		}

		public void setR13_call(BigDecimal r13_call) {
			this.r13_call = r13_call;
		}

		public BigDecimal getR13_savings() {
			return r13_savings;
		}

		public void setR13_savings(BigDecimal r13_savings) {
			this.r13_savings = r13_savings;
		}

		public BigDecimal getR13_notice_0to31() {
			return r13_notice_0to31;
		}

		public void setR13_notice_0to31(BigDecimal r13_notice_0to31) {
			this.r13_notice_0to31 = r13_notice_0to31;
		}

		public BigDecimal getR13_notice_32to88() {
			return r13_notice_32to88;
		}

		public void setR13_notice_32to88(BigDecimal r13_notice_32to88) {
			this.r13_notice_32to88 = r13_notice_32to88;
		}

		public BigDecimal getR13_fix_depo_91_day_depo() {
			return r13_fix_depo_91_day_depo;
		}

		public void setR13_fix_depo_91_day_depo(BigDecimal r13_fix_depo_91_day_depo) {
			this.r13_fix_depo_91_day_depo = r13_fix_depo_91_day_depo;
		}

		public BigDecimal getR13_fix_depo_1to2() {
			return r13_fix_depo_1to2;
		}

		public void setR13_fix_depo_1to2(BigDecimal r13_fix_depo_1to2) {
			this.r13_fix_depo_1to2 = r13_fix_depo_1to2;
		}

		public BigDecimal getR13_fix_depo_4to6() {
			return r13_fix_depo_4to6;
		}

		public void setR13_fix_depo_4to6(BigDecimal r13_fix_depo_4to6) {
			this.r13_fix_depo_4to6 = r13_fix_depo_4to6;
		}

		public BigDecimal getR13_fix_depo_7to12() {
			return r13_fix_depo_7to12;
		}

		public void setR13_fix_depo_7to12(BigDecimal r13_fix_depo_7to12) {
			this.r13_fix_depo_7to12 = r13_fix_depo_7to12;
		}

		public BigDecimal getR13_fix_depo_13to18() {
			return r13_fix_depo_13to18;
		}

		public void setR13_fix_depo_13to18(BigDecimal r13_fix_depo_13to18) {
			this.r13_fix_depo_13to18 = r13_fix_depo_13to18;
		}

		public BigDecimal getR13_fix_depo_19to24() {
			return r13_fix_depo_19to24;
		}

		public void setR13_fix_depo_19to24(BigDecimal r13_fix_depo_19to24) {
			this.r13_fix_depo_19to24 = r13_fix_depo_19to24;
		}

		public BigDecimal getR13_fix_depo_over24() {
			return r13_fix_depo_over24;
		}

		public void setR13_fix_depo_over24(BigDecimal r13_fix_depo_over24) {
			this.r13_fix_depo_over24 = r13_fix_depo_over24;
		}

		public BigDecimal getR13_cer_of_depo() {
			return r13_cer_of_depo;
		}

		public void setR13_cer_of_depo(BigDecimal r13_cer_of_depo) {
			this.r13_cer_of_depo = r13_cer_of_depo;
		}

		public BigDecimal getR13_total() {
			return r13_total;
		}

		public void setR13_total(BigDecimal r13_total) {
			this.r13_total = r13_total;
		}

		public BigDecimal getR13_pula_equivalent() {
			return r13_pula_equivalent;
		}

		public void setR13_pula_equivalent(BigDecimal r13_pula_equivalent) {
			this.r13_pula_equivalent = r13_pula_equivalent;
		}

		public BigDecimal getR13_avg_pula_equivalent() {
			return r13_avg_pula_equivalent;
		}

		public void setR13_avg_pula_equivalent(BigDecimal r13_avg_pula_equivalent) {
			this.r13_avg_pula_equivalent = r13_avg_pula_equivalent;
		}

		public String getR14_foreign_curr_acc_by_curr() {
			return r14_foreign_curr_acc_by_curr;
		}

		public void setR14_foreign_curr_acc_by_curr(String r14_foreign_curr_acc_by_curr) {
			this.r14_foreign_curr_acc_by_curr = r14_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR14_ex_rate_buy() {
			return r14_ex_rate_buy;
		}

		public void setR14_ex_rate_buy(BigDecimal r14_ex_rate_buy) {
			this.r14_ex_rate_buy = r14_ex_rate_buy;
		}

		public BigDecimal getR14_ex_rate_mid() {
			return r14_ex_rate_mid;
		}

		public void setR14_ex_rate_mid(BigDecimal r14_ex_rate_mid) {
			this.r14_ex_rate_mid = r14_ex_rate_mid;
		}

		public BigDecimal getR14_ex_rate_sell() {
			return r14_ex_rate_sell;
		}

		public void setR14_ex_rate_sell(BigDecimal r14_ex_rate_sell) {
			this.r14_ex_rate_sell = r14_ex_rate_sell;
		}

		public BigDecimal getR14_current() {
			return r14_current;
		}

		public void setR14_current(BigDecimal r14_current) {
			this.r14_current = r14_current;
		}

		public BigDecimal getR14_call() {
			return r14_call;
		}

		public void setR14_call(BigDecimal r14_call) {
			this.r14_call = r14_call;
		}

		public BigDecimal getR14_savings() {
			return r14_savings;
		}

		public void setR14_savings(BigDecimal r14_savings) {
			this.r14_savings = r14_savings;
		}

		public BigDecimal getR14_notice_0to31() {
			return r14_notice_0to31;
		}

		public void setR14_notice_0to31(BigDecimal r14_notice_0to31) {
			this.r14_notice_0to31 = r14_notice_0to31;
		}

		public BigDecimal getR14_notice_32to88() {
			return r14_notice_32to88;
		}

		public void setR14_notice_32to88(BigDecimal r14_notice_32to88) {
			this.r14_notice_32to88 = r14_notice_32to88;
		}

		public BigDecimal getR14_fix_depo_91_day_depo() {
			return r14_fix_depo_91_day_depo;
		}

		public void setR14_fix_depo_91_day_depo(BigDecimal r14_fix_depo_91_day_depo) {
			this.r14_fix_depo_91_day_depo = r14_fix_depo_91_day_depo;
		}

		public BigDecimal getR14_fix_depo_1to2() {
			return r14_fix_depo_1to2;
		}

		public void setR14_fix_depo_1to2(BigDecimal r14_fix_depo_1to2) {
			this.r14_fix_depo_1to2 = r14_fix_depo_1to2;
		}

		public BigDecimal getR14_fix_depo_4to6() {
			return r14_fix_depo_4to6;
		}

		public void setR14_fix_depo_4to6(BigDecimal r14_fix_depo_4to6) {
			this.r14_fix_depo_4to6 = r14_fix_depo_4to6;
		}

		public BigDecimal getR14_fix_depo_7to12() {
			return r14_fix_depo_7to12;
		}

		public void setR14_fix_depo_7to12(BigDecimal r14_fix_depo_7to12) {
			this.r14_fix_depo_7to12 = r14_fix_depo_7to12;
		}

		public BigDecimal getR14_fix_depo_13to18() {
			return r14_fix_depo_13to18;
		}

		public void setR14_fix_depo_13to18(BigDecimal r14_fix_depo_13to18) {
			this.r14_fix_depo_13to18 = r14_fix_depo_13to18;
		}

		public BigDecimal getR14_fix_depo_19to24() {
			return r14_fix_depo_19to24;
		}

		public void setR14_fix_depo_19to24(BigDecimal r14_fix_depo_19to24) {
			this.r14_fix_depo_19to24 = r14_fix_depo_19to24;
		}

		public BigDecimal getR14_fix_depo_over24() {
			return r14_fix_depo_over24;
		}

		public void setR14_fix_depo_over24(BigDecimal r14_fix_depo_over24) {
			this.r14_fix_depo_over24 = r14_fix_depo_over24;
		}

		public BigDecimal getR14_cer_of_depo() {
			return r14_cer_of_depo;
		}

		public void setR14_cer_of_depo(BigDecimal r14_cer_of_depo) {
			this.r14_cer_of_depo = r14_cer_of_depo;
		}

		public BigDecimal getR14_total() {
			return r14_total;
		}

		public void setR14_total(BigDecimal r14_total) {
			this.r14_total = r14_total;
		}

		public BigDecimal getR14_pula_equivalent() {
			return r14_pula_equivalent;
		}

		public void setR14_pula_equivalent(BigDecimal r14_pula_equivalent) {
			this.r14_pula_equivalent = r14_pula_equivalent;
		}

		public BigDecimal getR14_avg_pula_equivalent() {
			return r14_avg_pula_equivalent;
		}

		public void setR14_avg_pula_equivalent(BigDecimal r14_avg_pula_equivalent) {
			this.r14_avg_pula_equivalent = r14_avg_pula_equivalent;
		}

		public String getR15_foreign_curr_acc_by_curr() {
			return r15_foreign_curr_acc_by_curr;
		}

		public void setR15_foreign_curr_acc_by_curr(String r15_foreign_curr_acc_by_curr) {
			this.r15_foreign_curr_acc_by_curr = r15_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR15_ex_rate_buy() {
			return r15_ex_rate_buy;
		}

		public void setR15_ex_rate_buy(BigDecimal r15_ex_rate_buy) {
			this.r15_ex_rate_buy = r15_ex_rate_buy;
		}

		public BigDecimal getR15_ex_rate_mid() {
			return r15_ex_rate_mid;
		}

		public void setR15_ex_rate_mid(BigDecimal r15_ex_rate_mid) {
			this.r15_ex_rate_mid = r15_ex_rate_mid;
		}

		public BigDecimal getR15_ex_rate_sell() {
			return r15_ex_rate_sell;
		}

		public void setR15_ex_rate_sell(BigDecimal r15_ex_rate_sell) {
			this.r15_ex_rate_sell = r15_ex_rate_sell;
		}

		public BigDecimal getR15_current() {
			return r15_current;
		}

		public void setR15_current(BigDecimal r15_current) {
			this.r15_current = r15_current;
		}

		public BigDecimal getR15_call() {
			return r15_call;
		}

		public void setR15_call(BigDecimal r15_call) {
			this.r15_call = r15_call;
		}

		public BigDecimal getR15_savings() {
			return r15_savings;
		}

		public void setR15_savings(BigDecimal r15_savings) {
			this.r15_savings = r15_savings;
		}

		public BigDecimal getR15_notice_0to31() {
			return r15_notice_0to31;
		}

		public void setR15_notice_0to31(BigDecimal r15_notice_0to31) {
			this.r15_notice_0to31 = r15_notice_0to31;
		}

		public BigDecimal getR15_notice_32to88() {
			return r15_notice_32to88;
		}

		public void setR15_notice_32to88(BigDecimal r15_notice_32to88) {
			this.r15_notice_32to88 = r15_notice_32to88;
		}

		public BigDecimal getR15_fix_depo_91_day_depo() {
			return r15_fix_depo_91_day_depo;
		}

		public void setR15_fix_depo_91_day_depo(BigDecimal r15_fix_depo_91_day_depo) {
			this.r15_fix_depo_91_day_depo = r15_fix_depo_91_day_depo;
		}

		public BigDecimal getR15_fix_depo_1to2() {
			return r15_fix_depo_1to2;
		}

		public void setR15_fix_depo_1to2(BigDecimal r15_fix_depo_1to2) {
			this.r15_fix_depo_1to2 = r15_fix_depo_1to2;
		}

		public BigDecimal getR15_fix_depo_4to6() {
			return r15_fix_depo_4to6;
		}

		public void setR15_fix_depo_4to6(BigDecimal r15_fix_depo_4to6) {
			this.r15_fix_depo_4to6 = r15_fix_depo_4to6;
		}

		public BigDecimal getR15_fix_depo_7to12() {
			return r15_fix_depo_7to12;
		}

		public void setR15_fix_depo_7to12(BigDecimal r15_fix_depo_7to12) {
			this.r15_fix_depo_7to12 = r15_fix_depo_7to12;
		}

		public BigDecimal getR15_fix_depo_13to18() {
			return r15_fix_depo_13to18;
		}

		public void setR15_fix_depo_13to18(BigDecimal r15_fix_depo_13to18) {
			this.r15_fix_depo_13to18 = r15_fix_depo_13to18;
		}

		public BigDecimal getR15_fix_depo_19to24() {
			return r15_fix_depo_19to24;
		}

		public void setR15_fix_depo_19to24(BigDecimal r15_fix_depo_19to24) {
			this.r15_fix_depo_19to24 = r15_fix_depo_19to24;
		}

		public BigDecimal getR15_fix_depo_over24() {
			return r15_fix_depo_over24;
		}

		public void setR15_fix_depo_over24(BigDecimal r15_fix_depo_over24) {
			this.r15_fix_depo_over24 = r15_fix_depo_over24;
		}

		public BigDecimal getR15_cer_of_depo() {
			return r15_cer_of_depo;
		}

		public void setR15_cer_of_depo(BigDecimal r15_cer_of_depo) {
			this.r15_cer_of_depo = r15_cer_of_depo;
		}

		public BigDecimal getR15_total() {
			return r15_total;
		}

		public void setR15_total(BigDecimal r15_total) {
			this.r15_total = r15_total;
		}

		public BigDecimal getR15_pula_equivalent() {
			return r15_pula_equivalent;
		}

		public void setR15_pula_equivalent(BigDecimal r15_pula_equivalent) {
			this.r15_pula_equivalent = r15_pula_equivalent;
		}

		public BigDecimal getR15_avg_pula_equivalent() {
			return r15_avg_pula_equivalent;
		}

		public void setR15_avg_pula_equivalent(BigDecimal r15_avg_pula_equivalent) {
			this.r15_avg_pula_equivalent = r15_avg_pula_equivalent;
		}

		public String getR16_foreign_curr_acc_by_curr() {
			return r16_foreign_curr_acc_by_curr;
		}

		public void setR16_foreign_curr_acc_by_curr(String r16_foreign_curr_acc_by_curr) {
			this.r16_foreign_curr_acc_by_curr = r16_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR16_ex_rate_buy() {
			return r16_ex_rate_buy;
		}

		public void setR16_ex_rate_buy(BigDecimal r16_ex_rate_buy) {
			this.r16_ex_rate_buy = r16_ex_rate_buy;
		}

		public BigDecimal getR16_ex_rate_mid() {
			return r16_ex_rate_mid;
		}

		public void setR16_ex_rate_mid(BigDecimal r16_ex_rate_mid) {
			this.r16_ex_rate_mid = r16_ex_rate_mid;
		}

		public BigDecimal getR16_ex_rate_sell() {
			return r16_ex_rate_sell;
		}

		public void setR16_ex_rate_sell(BigDecimal r16_ex_rate_sell) {
			this.r16_ex_rate_sell = r16_ex_rate_sell;
		}

		public BigDecimal getR16_current() {
			return r16_current;
		}

		public void setR16_current(BigDecimal r16_current) {
			this.r16_current = r16_current;
		}

		public BigDecimal getR16_call() {
			return r16_call;
		}

		public void setR16_call(BigDecimal r16_call) {
			this.r16_call = r16_call;
		}

		public BigDecimal getR16_savings() {
			return r16_savings;
		}

		public void setR16_savings(BigDecimal r16_savings) {
			this.r16_savings = r16_savings;
		}

		public BigDecimal getR16_notice_0to31() {
			return r16_notice_0to31;
		}

		public void setR16_notice_0to31(BigDecimal r16_notice_0to31) {
			this.r16_notice_0to31 = r16_notice_0to31;
		}

		public BigDecimal getR16_notice_32to88() {
			return r16_notice_32to88;
		}

		public void setR16_notice_32to88(BigDecimal r16_notice_32to88) {
			this.r16_notice_32to88 = r16_notice_32to88;
		}

		public BigDecimal getR16_fix_depo_91_day_depo() {
			return r16_fix_depo_91_day_depo;
		}

		public void setR16_fix_depo_91_day_depo(BigDecimal r16_fix_depo_91_day_depo) {
			this.r16_fix_depo_91_day_depo = r16_fix_depo_91_day_depo;
		}

		public BigDecimal getR16_fix_depo_1to2() {
			return r16_fix_depo_1to2;
		}

		public void setR16_fix_depo_1to2(BigDecimal r16_fix_depo_1to2) {
			this.r16_fix_depo_1to2 = r16_fix_depo_1to2;
		}

		public BigDecimal getR16_fix_depo_4to6() {
			return r16_fix_depo_4to6;
		}

		public void setR16_fix_depo_4to6(BigDecimal r16_fix_depo_4to6) {
			this.r16_fix_depo_4to6 = r16_fix_depo_4to6;
		}

		public BigDecimal getR16_fix_depo_7to12() {
			return r16_fix_depo_7to12;
		}

		public void setR16_fix_depo_7to12(BigDecimal r16_fix_depo_7to12) {
			this.r16_fix_depo_7to12 = r16_fix_depo_7to12;
		}

		public BigDecimal getR16_fix_depo_13to18() {
			return r16_fix_depo_13to18;
		}

		public void setR16_fix_depo_13to18(BigDecimal r16_fix_depo_13to18) {
			this.r16_fix_depo_13to18 = r16_fix_depo_13to18;
		}

		public BigDecimal getR16_fix_depo_19to24() {
			return r16_fix_depo_19to24;
		}

		public void setR16_fix_depo_19to24(BigDecimal r16_fix_depo_19to24) {
			this.r16_fix_depo_19to24 = r16_fix_depo_19to24;
		}

		public BigDecimal getR16_fix_depo_over24() {
			return r16_fix_depo_over24;
		}

		public void setR16_fix_depo_over24(BigDecimal r16_fix_depo_over24) {
			this.r16_fix_depo_over24 = r16_fix_depo_over24;
		}

		public BigDecimal getR16_cer_of_depo() {
			return r16_cer_of_depo;
		}

		public void setR16_cer_of_depo(BigDecimal r16_cer_of_depo) {
			this.r16_cer_of_depo = r16_cer_of_depo;
		}

		public BigDecimal getR16_total() {
			return r16_total;
		}

		public void setR16_total(BigDecimal r16_total) {
			this.r16_total = r16_total;
		}

		public BigDecimal getR16_pula_equivalent() {
			return r16_pula_equivalent;
		}

		public void setR16_pula_equivalent(BigDecimal r16_pula_equivalent) {
			this.r16_pula_equivalent = r16_pula_equivalent;
		}

		public BigDecimal getR16_avg_pula_equivalent() {
			return r16_avg_pula_equivalent;
		}

		public void setR16_avg_pula_equivalent(BigDecimal r16_avg_pula_equivalent) {
			this.r16_avg_pula_equivalent = r16_avg_pula_equivalent;
		}

		public String getR17_foreign_curr_acc_by_curr() {
			return r17_foreign_curr_acc_by_curr;
		}

		public void setR17_foreign_curr_acc_by_curr(String r17_foreign_curr_acc_by_curr) {
			this.r17_foreign_curr_acc_by_curr = r17_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR17_ex_rate_buy() {
			return r17_ex_rate_buy;
		}

		public void setR17_ex_rate_buy(BigDecimal r17_ex_rate_buy) {
			this.r17_ex_rate_buy = r17_ex_rate_buy;
		}

		public BigDecimal getR17_ex_rate_mid() {
			return r17_ex_rate_mid;
		}

		public void setR17_ex_rate_mid(BigDecimal r17_ex_rate_mid) {
			this.r17_ex_rate_mid = r17_ex_rate_mid;
		}

		public BigDecimal getR17_ex_rate_sell() {
			return r17_ex_rate_sell;
		}

		public void setR17_ex_rate_sell(BigDecimal r17_ex_rate_sell) {
			this.r17_ex_rate_sell = r17_ex_rate_sell;
		}

		public BigDecimal getR17_current() {
			return r17_current;
		}

		public void setR17_current(BigDecimal r17_current) {
			this.r17_current = r17_current;
		}

		public BigDecimal getR17_call() {
			return r17_call;
		}

		public void setR17_call(BigDecimal r17_call) {
			this.r17_call = r17_call;
		}

		public BigDecimal getR17_savings() {
			return r17_savings;
		}

		public void setR17_savings(BigDecimal r17_savings) {
			this.r17_savings = r17_savings;
		}

		public BigDecimal getR17_notice_0to31() {
			return r17_notice_0to31;
		}

		public void setR17_notice_0to31(BigDecimal r17_notice_0to31) {
			this.r17_notice_0to31 = r17_notice_0to31;
		}

		public BigDecimal getR17_notice_32to88() {
			return r17_notice_32to88;
		}

		public void setR17_notice_32to88(BigDecimal r17_notice_32to88) {
			this.r17_notice_32to88 = r17_notice_32to88;
		}

		public BigDecimal getR17_fix_depo_91_day_depo() {
			return r17_fix_depo_91_day_depo;
		}

		public void setR17_fix_depo_91_day_depo(BigDecimal r17_fix_depo_91_day_depo) {
			this.r17_fix_depo_91_day_depo = r17_fix_depo_91_day_depo;
		}

		public BigDecimal getR17_fix_depo_1to2() {
			return r17_fix_depo_1to2;
		}

		public void setR17_fix_depo_1to2(BigDecimal r17_fix_depo_1to2) {
			this.r17_fix_depo_1to2 = r17_fix_depo_1to2;
		}

		public BigDecimal getR17_fix_depo_4to6() {
			return r17_fix_depo_4to6;
		}

		public void setR17_fix_depo_4to6(BigDecimal r17_fix_depo_4to6) {
			this.r17_fix_depo_4to6 = r17_fix_depo_4to6;
		}

		public BigDecimal getR17_fix_depo_7to12() {
			return r17_fix_depo_7to12;
		}

		public void setR17_fix_depo_7to12(BigDecimal r17_fix_depo_7to12) {
			this.r17_fix_depo_7to12 = r17_fix_depo_7to12;
		}

		public BigDecimal getR17_fix_depo_13to18() {
			return r17_fix_depo_13to18;
		}

		public void setR17_fix_depo_13to18(BigDecimal r17_fix_depo_13to18) {
			this.r17_fix_depo_13to18 = r17_fix_depo_13to18;
		}

		public BigDecimal getR17_fix_depo_19to24() {
			return r17_fix_depo_19to24;
		}

		public void setR17_fix_depo_19to24(BigDecimal r17_fix_depo_19to24) {
			this.r17_fix_depo_19to24 = r17_fix_depo_19to24;
		}

		public BigDecimal getR17_fix_depo_over24() {
			return r17_fix_depo_over24;
		}

		public void setR17_fix_depo_over24(BigDecimal r17_fix_depo_over24) {
			this.r17_fix_depo_over24 = r17_fix_depo_over24;
		}

		public BigDecimal getR17_cer_of_depo() {
			return r17_cer_of_depo;
		}

		public void setR17_cer_of_depo(BigDecimal r17_cer_of_depo) {
			this.r17_cer_of_depo = r17_cer_of_depo;
		}

		public BigDecimal getR17_total() {
			return r17_total;
		}

		public void setR17_total(BigDecimal r17_total) {
			this.r17_total = r17_total;
		}

		public BigDecimal getR17_pula_equivalent() {
			return r17_pula_equivalent;
		}

		public void setR17_pula_equivalent(BigDecimal r17_pula_equivalent) {
			this.r17_pula_equivalent = r17_pula_equivalent;
		}

		public BigDecimal getR17_avg_pula_equivalent() {
			return r17_avg_pula_equivalent;
		}

		public void setR17_avg_pula_equivalent(BigDecimal r17_avg_pula_equivalent) {
			this.r17_avg_pula_equivalent = r17_avg_pula_equivalent;
		}

		public String getR18_foreign_curr_acc_by_curr() {
			return r18_foreign_curr_acc_by_curr;
		}

		public void setR18_foreign_curr_acc_by_curr(String r18_foreign_curr_acc_by_curr) {
			this.r18_foreign_curr_acc_by_curr = r18_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR18_ex_rate_buy() {
			return r18_ex_rate_buy;
		}

		public void setR18_ex_rate_buy(BigDecimal r18_ex_rate_buy) {
			this.r18_ex_rate_buy = r18_ex_rate_buy;
		}

		public BigDecimal getR18_ex_rate_mid() {
			return r18_ex_rate_mid;
		}

		public void setR18_ex_rate_mid(BigDecimal r18_ex_rate_mid) {
			this.r18_ex_rate_mid = r18_ex_rate_mid;
		}

		public BigDecimal getR18_ex_rate_sell() {
			return r18_ex_rate_sell;
		}

		public void setR18_ex_rate_sell(BigDecimal r18_ex_rate_sell) {
			this.r18_ex_rate_sell = r18_ex_rate_sell;
		}

		public BigDecimal getR18_current() {
			return r18_current;
		}

		public void setR18_current(BigDecimal r18_current) {
			this.r18_current = r18_current;
		}

		public BigDecimal getR18_call() {
			return r18_call;
		}

		public void setR18_call(BigDecimal r18_call) {
			this.r18_call = r18_call;
		}

		public BigDecimal getR18_savings() {
			return r18_savings;
		}

		public void setR18_savings(BigDecimal r18_savings) {
			this.r18_savings = r18_savings;
		}

		public BigDecimal getR18_notice_0to31() {
			return r18_notice_0to31;
		}

		public void setR18_notice_0to31(BigDecimal r18_notice_0to31) {
			this.r18_notice_0to31 = r18_notice_0to31;
		}

		public BigDecimal getR18_notice_32to88() {
			return r18_notice_32to88;
		}

		public void setR18_notice_32to88(BigDecimal r18_notice_32to88) {
			this.r18_notice_32to88 = r18_notice_32to88;
		}

		public BigDecimal getR18_fix_depo_91_day_depo() {
			return r18_fix_depo_91_day_depo;
		}

		public void setR18_fix_depo_91_day_depo(BigDecimal r18_fix_depo_91_day_depo) {
			this.r18_fix_depo_91_day_depo = r18_fix_depo_91_day_depo;
		}

		public BigDecimal getR18_fix_depo_1to2() {
			return r18_fix_depo_1to2;
		}

		public void setR18_fix_depo_1to2(BigDecimal r18_fix_depo_1to2) {
			this.r18_fix_depo_1to2 = r18_fix_depo_1to2;
		}

		public BigDecimal getR18_fix_depo_4to6() {
			return r18_fix_depo_4to6;
		}

		public void setR18_fix_depo_4to6(BigDecimal r18_fix_depo_4to6) {
			this.r18_fix_depo_4to6 = r18_fix_depo_4to6;
		}

		public BigDecimal getR18_fix_depo_7to12() {
			return r18_fix_depo_7to12;
		}

		public void setR18_fix_depo_7to12(BigDecimal r18_fix_depo_7to12) {
			this.r18_fix_depo_7to12 = r18_fix_depo_7to12;
		}

		public BigDecimal getR18_fix_depo_13to18() {
			return r18_fix_depo_13to18;
		}

		public void setR18_fix_depo_13to18(BigDecimal r18_fix_depo_13to18) {
			this.r18_fix_depo_13to18 = r18_fix_depo_13to18;
		}

		public BigDecimal getR18_fix_depo_19to24() {
			return r18_fix_depo_19to24;
		}

		public void setR18_fix_depo_19to24(BigDecimal r18_fix_depo_19to24) {
			this.r18_fix_depo_19to24 = r18_fix_depo_19to24;
		}

		public BigDecimal getR18_fix_depo_over24() {
			return r18_fix_depo_over24;
		}

		public void setR18_fix_depo_over24(BigDecimal r18_fix_depo_over24) {
			this.r18_fix_depo_over24 = r18_fix_depo_over24;
		}

		public BigDecimal getR18_cer_of_depo() {
			return r18_cer_of_depo;
		}

		public void setR18_cer_of_depo(BigDecimal r18_cer_of_depo) {
			this.r18_cer_of_depo = r18_cer_of_depo;
		}

		public BigDecimal getR18_total() {
			return r18_total;
		}

		public void setR18_total(BigDecimal r18_total) {
			this.r18_total = r18_total;
		}

		public BigDecimal getR18_pula_equivalent() {
			return r18_pula_equivalent;
		}

		public void setR18_pula_equivalent(BigDecimal r18_pula_equivalent) {
			this.r18_pula_equivalent = r18_pula_equivalent;
		}

		public BigDecimal getR18_avg_pula_equivalent() {
			return r18_avg_pula_equivalent;
		}

		public void setR18_avg_pula_equivalent(BigDecimal r18_avg_pula_equivalent) {
			this.r18_avg_pula_equivalent = r18_avg_pula_equivalent;
		}

		public Date getReportDate() {
			return reportDate;
		}

		public void setReportDate(Date reportDate) {
			this.reportDate = reportDate;
		}

		public BigDecimal getReportVersion() {
			return reportVersion;
		}

		public void setReportVersion(BigDecimal reportVersion) {
			this.reportVersion = reportVersion;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}

		public BigDecimal getR28_import() {
			return r28_import;
		}

		public void setR28_import(BigDecimal r28_import) {
			this.r28_import = r28_import;
		}

		public BigDecimal getR28_investment() {
			return r28_investment;
		}

		public void setR28_investment(BigDecimal r28_investment) {
			this.r28_investment = r28_investment;
		}

		public BigDecimal getR28_other() {
			return r28_other;
		}

		public void setR28_other(BigDecimal r28_other) {
			this.r28_other = r28_other;
		}

		public BigDecimal getR29_import() {
			return r29_import;
		}

		public void setR29_import(BigDecimal r29_import) {
			this.r29_import = r29_import;
		}

		public BigDecimal getR29_investment() {
			return r29_investment;
		}

		public void setR29_investment(BigDecimal r29_investment) {
			this.r29_investment = r29_investment;
		}

		public BigDecimal getR29_other() {
			return r29_other;
		}

		public void setR29_other(BigDecimal r29_other) {
			this.r29_other = r29_other;
		}

		public BigDecimal getR30_import() {
			return r30_import;
		}

		public void setR30_import(BigDecimal r30_import) {
			this.r30_import = r30_import;
		}

		public BigDecimal getR30_investment() {
			return r30_investment;
		}

		public void setR30_investment(BigDecimal r30_investment) {
			this.r30_investment = r30_investment;
		}

		public BigDecimal getR30_other() {
			return r30_other;
		}

		public void setR30_other(BigDecimal r30_other) {
			this.r30_other = r30_other;
		}

		public BigDecimal getR31_import() {
			return r31_import;
		}

		public void setR31_import(BigDecimal r31_import) {
			this.r31_import = r31_import;
		}

		public BigDecimal getR31_investment() {
			return r31_investment;
		}

		public void setR31_investment(BigDecimal r31_investment) {
			this.r31_investment = r31_investment;
		}

		public BigDecimal getR31_other() {
			return r31_other;
		}

		public void setR31_other(BigDecimal r31_other) {
			this.r31_other = r31_other;
		}

		public BigDecimal getR32_import() {
			return r32_import;
		}

		public void setR32_import(BigDecimal r32_import) {
			this.r32_import = r32_import;
		}

		public BigDecimal getR32_investment() {
			return r32_investment;
		}

		public void setR32_investment(BigDecimal r32_investment) {
			this.r32_investment = r32_investment;
		}

		public BigDecimal getR32_other() {
			return r32_other;
		}

		public void setR32_other(BigDecimal r32_other) {
			this.r32_other = r32_other;
		}

		public BigDecimal getR33_import() {
			return r33_import;
		}

		public void setR33_import(BigDecimal r33_import) {
			this.r33_import = r33_import;
		}

		public BigDecimal getR33_investment() {
			return r33_investment;
		}

		public void setR33_investment(BigDecimal r33_investment) {
			this.r33_investment = r33_investment;
		}

		public BigDecimal getR33_other() {
			return r33_other;
		}

		public void setR33_other(BigDecimal r33_other) {
			this.r33_other = r33_other;
		}

		public BigDecimal getR34_import() {
			return r34_import;
		}

		public void setR34_import(BigDecimal r34_import) {
			this.r34_import = r34_import;
		}

		public BigDecimal getR34_investment() {
			return r34_investment;
		}

		public void setR34_investment(BigDecimal r34_investment) {
			this.r34_investment = r34_investment;
		}

		public BigDecimal getR34_other() {
			return r34_other;
		}

		public void setR34_other(BigDecimal r34_other) {
			this.r34_other = r34_other;
		}

		public BigDecimal getR28_residents() {
			return r28_residents;
		}

		public void setR28_residents(BigDecimal r28_residents) {
			this.r28_residents = r28_residents;
		}

		public BigDecimal getR28_non_residents() {
			return r28_non_residents;
		}

		public void setR28_non_residents(BigDecimal r28_non_residents) {
			this.r28_non_residents = r28_non_residents;
		}

		public BigDecimal getR29_residents() {
			return r29_residents;
		}

		public void setR29_residents(BigDecimal r29_residents) {
			this.r29_residents = r29_residents;
		}

		public BigDecimal getR29_non_residents() {
			return r29_non_residents;
		}

		public void setR29_non_residents(BigDecimal r29_non_residents) {
			this.r29_non_residents = r29_non_residents;
		}

		public BigDecimal getR30_residents() {
			return r30_residents;
		}

		public void setR30_residents(BigDecimal r30_residents) {
			this.r30_residents = r30_residents;
		}

		public BigDecimal getR30_non_residents() {
			return r30_non_residents;
		}

		public void setR30_non_residents(BigDecimal r30_non_residents) {
			this.r30_non_residents = r30_non_residents;
		}

		public BigDecimal getR31_residents() {
			return r31_residents;
		}

		public void setR31_residents(BigDecimal r31_residents) {
			this.r31_residents = r31_residents;
		}

		public BigDecimal getR31_non_residents() {
			return r31_non_residents;
		}

		public void setR31_non_residents(BigDecimal r31_non_residents) {
			this.r31_non_residents = r31_non_residents;
		}

		public BigDecimal getR32_residents() {
			return r32_residents;
		}

		public void setR32_residents(BigDecimal r32_residents) {
			this.r32_residents = r32_residents;
		}

		public BigDecimal getR32_non_residents() {
			return r32_non_residents;
		}

		public void setR32_non_residents(BigDecimal r32_non_residents) {
			this.r32_non_residents = r32_non_residents;
		}

		public BigDecimal getR33_residents() {
			return r33_residents;
		}

		public void setR33_residents(BigDecimal r33_residents) {
			this.r33_residents = r33_residents;
		}

		public BigDecimal getR33_non_residents() {
			return r33_non_residents;
		}

		public void setR33_non_residents(BigDecimal r33_non_residents) {
			this.r33_non_residents = r33_non_residents;
		}

		public BigDecimal getR34_residents() {
			return r34_residents;
		}

		public void setR34_residents(BigDecimal r34_residents) {
			this.r34_residents = r34_residents;
		}

		public BigDecimal getR34_non_residents() {
			return r34_non_residents;
		}

		public void setR34_non_residents(BigDecimal r34_non_residents) {
			this.r34_non_residents = r34_non_residents;
		}

	}

	// ------------------------------
	// ENTITY: BRRS_M_DEP3_DETAILTABLE
	// ------------------------------
	public static class M_DEP3_Detail_Entity {

		@Column(name = "CUST_ID")
		private String custId;

		@Id
		@Column(name = "ACCT_NUMBER")
		private String acctNumber;

		@Column(name = "ACCT_NAME")
		private String acctName;

		@Column(name = "DATA_TYPE")
		private String dataType;

		@Column(name = "REPORT_LABEL")
		private String reportLabel;

		@Column(name = "REPORT_ADDL_CRITERIA_1")
		private String reportAddlCriteria1;

		@Column(name = "REPORT_REMARKS")
		private String reportRemarks;

		@Column(name = "MODIFICATION_REMARKS")
		private String modificationRemarks;

		@Column(name = "DATA_ENTRY_VERSION")
		private String dataEntryVersion;

		@Column(name = "ACCT_BALANCE_IN_PULA")
		private BigDecimal acctBalanceInpula;

		@Column(name = "REPORT_DATE")
		private Date reportDate;

		@Column(name = "REPORT_NAME")
		private String reportName;

		@Column(name = "CREATE_USER")
		private String createUser;

		@Column(name = "CREATE_TIME")
		private Date createTime;

		@Column(name = "MODIFY_USER")
		private String modifyUser;

		@Column(name = "MODIFY_TIME")
		private Date modifyTime;

		@Column(name = "VERIFY_USER")
		private String verifyUser;

		@Column(name = "VERIFY_TIME")
		private Date verifyTime;

		@Column(name = "ENTITY_FLG")
		private String entityFlg;

		@Column(name = "MODIFY_FLG")
		private String modifyFlg;

		@Column(name = "DEL_FLG")
		private String delFlg;

		@Column(name = "CCY")
		private String ccy;

		@Column(name = "SEGMENT")
		private String segment;

		@Column(name = "TYPE")
		private String type;

		@Column(name = "MAT_BUCK_1")
		private String matBuck1;

		@Column(name = "EX_RATE_BUY")
		private BigDecimal exRateBuy;

		@Column(name = "EX_RATE_SELL")
		private BigDecimal exRateSell;

		@Column(name = "NOTICE_0TO31")
		private BigDecimal notice0to31;

		@Column(name = "NOTICE_32TO88")
		private BigDecimal notice32to88;

		@Column(name = "CER_OF_DEPO")
		private BigDecimal cerOfDepo;

		@Column(name = "IMPORT")
		private BigDecimal importValue; // 'import' is Java keyword

		@Column(name = "INVESTMENT")
		private BigDecimal investment;

		@Column(name = "OTHER")
		private BigDecimal other;

		@Column(name = "RESIDENTS")
		private BigDecimal residents;

		@Column(name = "NON_RESIDENTS")
		private BigDecimal nonResidents;

		@Column(name = "SNO")
		private Long sno;

		@Column(name = "REPORT_CODE")
		private String reportCode;

		public M_DEP3_Detail_Entity() {
			super();
			// TODO Auto-generated constructor stub
		}

		public String getCustId() {
			return custId;
		}

		public void setCustId(String custId) {
			this.custId = custId;
		}

		public String getAcctNumber() {
			return acctNumber;
		}

		public void setAcctNumber(String acctNumber) {
			this.acctNumber = acctNumber;
		}

		public String getAcctName() {
			return acctName;
		}

		public void setAcctName(String acctName) {
			this.acctName = acctName;
		}

		public String getDataType() {
			return dataType;
		}

		public void setDataType(String dataType) {
			this.dataType = dataType;
		}

		public String getReportLabel() {
			return reportLabel;
		}

		public void setReportLabel(String reportLabel) {
			this.reportLabel = reportLabel;
		}

		public String getReportAddlCriteria1() {
			return reportAddlCriteria1;
		}

		public void setReportAddlCriteria1(String reportAddlCriteria1) {
			this.reportAddlCriteria1 = reportAddlCriteria1;
		}

		public String getReportRemarks() {
			return reportRemarks;
		}

		public void setReportRemarks(String reportRemarks) {
			this.reportRemarks = reportRemarks;
		}

		public String getModificationRemarks() {
			return modificationRemarks;
		}

		public void setModificationRemarks(String modificationRemarks) {
			this.modificationRemarks = modificationRemarks;
		}

		public String getDataEntryVersion() {
			return dataEntryVersion;
		}

		public void setDataEntryVersion(String dataEntryVersion) {
			this.dataEntryVersion = dataEntryVersion;
		}

		public BigDecimal getAcctBalanceInpula() {
			return acctBalanceInpula;
		}

		public void setAcctBalanceInpula(BigDecimal acctBalanceInpula) {
			this.acctBalanceInpula = acctBalanceInpula;
		}

		public Date getReportDate() {
			return reportDate;
		}

		public void setReportDate(Date reportDate) {
			this.reportDate = reportDate;
		}

		public String getReportName() {
			return reportName;
		}

		public void setReportName(String reportName) {
			this.reportName = reportName;
		}

		public String getCreateUser() {
			return createUser;
		}

		public void setCreateUser(String createUser) {
			this.createUser = createUser;
		}

		public Date getCreateTime() {
			return createTime;
		}

		public void setCreateTime(Date createTime) {
			this.createTime = createTime;
		}

		public String getModifyUser() {
			return modifyUser;
		}

		public void setModifyUser(String modifyUser) {
			this.modifyUser = modifyUser;
		}

		public Date getModifyTime() {
			return modifyTime;
		}

		public void setModifyTime(Date modifyTime) {
			this.modifyTime = modifyTime;
		}

		public String getVerifyUser() {
			return verifyUser;
		}

		public void setVerifyUser(String verifyUser) {
			this.verifyUser = verifyUser;
		}

		public Date getVerifyTime() {
			return verifyTime;
		}

		public void setVerifyTime(Date verifyTime) {
			this.verifyTime = verifyTime;
		}

		public String getEntityFlg() {
			return entityFlg;
		}

		public void setEntityFlg(String entityFlg) {
			this.entityFlg = entityFlg;
		}

		public String getModifyFlg() {
			return modifyFlg;
		}

		public void setModifyFlg(String modifyFlg) {
			this.modifyFlg = modifyFlg;
		}

		public String getDelFlg() {
			return delFlg;
		}

		public void setDelFlg(String delFlg) {
			this.delFlg = delFlg;
		}

		public String getCcy() {
			return ccy;
		}

		public void setCcy(String ccy) {
			this.ccy = ccy;
		}

		public String getSegment() {
			return segment;
		}

		public void setSegment(String segment) {
			this.segment = segment;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public String getMatBuck1() {
			return matBuck1;
		}

		public void setMatBuck1(String matBuck1) {
			this.matBuck1 = matBuck1;
		}

		public BigDecimal getExRateBuy() {
			return exRateBuy;
		}

		public void setExRateBuy(BigDecimal exRateBuy) {
			this.exRateBuy = exRateBuy;
		}

		public BigDecimal getExRateSell() {
			return exRateSell;
		}

		public void setExRateSell(BigDecimal exRateSell) {
			this.exRateSell = exRateSell;
		}

		public BigDecimal getNotice0to31() {
			return notice0to31;
		}

		public void setNotice0to31(BigDecimal notice0to31) {
			this.notice0to31 = notice0to31;
		}

		public BigDecimal getNotice32to88() {
			return notice32to88;
		}

		public void setNotice32to88(BigDecimal notice32to88) {
			this.notice32to88 = notice32to88;
		}

		public BigDecimal getCerOfDepo() {
			return cerOfDepo;
		}

		public void setCerOfDepo(BigDecimal cerOfDepo) {
			this.cerOfDepo = cerOfDepo;
		}

		public BigDecimal getImportValue() {
			return importValue;
		}

		public void setImportValue(BigDecimal importValue) {
			this.importValue = importValue;
		}

		public BigDecimal getInvestment() {
			return investment;
		}

		public void setInvestment(BigDecimal investment) {
			this.investment = investment;
		}

		public BigDecimal getOther() {
			return other;
		}

		public void setOther(BigDecimal other) {
			this.other = other;
		}

		public BigDecimal getResidents() {
			return residents;
		}

		public void setResidents(BigDecimal residents) {
			this.residents = residents;
		}

		public BigDecimal getNonResidents() {
			return nonResidents;
		}

		public void setNonResidents(BigDecimal nonResidents) {
			this.nonResidents = nonResidents;
		}

		public Long getSno() {
			return sno;
		}

		public void setSno(Long sno) {
			this.sno = sno;
		}

		public String getReportCode() {
			return reportCode;
		}

		public void setReportCode(String reportCode) {
			this.reportCode = reportCode;
		}

	}

	// ------------------------------
	// ENTITY: BRRS_M_DEP3_ARCHIVALTABLE_SUMMARY
	// ------------------------------
	public static class M_DEP3_Archival_Summary_Entity {

		private String r11_foreign_curr_acc_by_curr;
		private BigDecimal r11_ex_rate_buy;
		private BigDecimal r11_ex_rate_mid;
		private BigDecimal r11_ex_rate_sell;
		private BigDecimal r11_current;
		private BigDecimal r11_call;
		private BigDecimal r11_savings;
		private BigDecimal r11_notice_0to31;
		private BigDecimal r11_notice_32to88;
		private BigDecimal r11_fix_depo_91_day_depo;
		private BigDecimal r11_fix_depo_1to2;
		private BigDecimal r11_fix_depo_4to6;
		private BigDecimal r11_fix_depo_7to12;
		private BigDecimal r11_fix_depo_13to18;
		private BigDecimal r11_fix_depo_19to24;
		private BigDecimal r11_fix_depo_over24;
		private BigDecimal r11_cer_of_depo;
		private BigDecimal r11_total;
		private BigDecimal r11_pula_equivalent;
		private BigDecimal r11_avg_pula_equivalent;

		private String r12_foreign_curr_acc_by_curr;
		private BigDecimal r12_ex_rate_buy;
		private BigDecimal r12_ex_rate_mid;
		private BigDecimal r12_ex_rate_sell;
		private BigDecimal r12_current;
		private BigDecimal r12_call;
		private BigDecimal r12_savings;
		private BigDecimal r12_notice_0to31;
		private BigDecimal r12_notice_32to88;
		private BigDecimal r12_fix_depo_91_day_depo;
		private BigDecimal r12_fix_depo_1to2;
		private BigDecimal r12_fix_depo_4to6;
		private BigDecimal r12_fix_depo_7to12;
		private BigDecimal r12_fix_depo_13to18;
		private BigDecimal r12_fix_depo_19to24;
		private BigDecimal r12_fix_depo_over24;
		private BigDecimal r12_cer_of_depo;
		private BigDecimal r12_total;
		private BigDecimal r12_pula_equivalent;
		private BigDecimal r12_avg_pula_equivalent;

		private String r13_foreign_curr_acc_by_curr;
		private BigDecimal r13_ex_rate_buy;
		private BigDecimal r13_ex_rate_mid;
		private BigDecimal r13_ex_rate_sell;
		private BigDecimal r13_current;
		private BigDecimal r13_call;
		private BigDecimal r13_savings;
		private BigDecimal r13_notice_0to31;
		private BigDecimal r13_notice_32to88;
		private BigDecimal r13_fix_depo_91_day_depo;
		private BigDecimal r13_fix_depo_1to2;
		private BigDecimal r13_fix_depo_4to6;
		private BigDecimal r13_fix_depo_7to12;
		private BigDecimal r13_fix_depo_13to18;
		private BigDecimal r13_fix_depo_19to24;
		private BigDecimal r13_fix_depo_over24;
		private BigDecimal r13_cer_of_depo;
		private BigDecimal r13_total;
		private BigDecimal r13_pula_equivalent;
		private BigDecimal r13_avg_pula_equivalent;

		private String r14_foreign_curr_acc_by_curr;
		private BigDecimal r14_ex_rate_buy;
		private BigDecimal r14_ex_rate_mid;
		private BigDecimal r14_ex_rate_sell;
		private BigDecimal r14_current;
		private BigDecimal r14_call;
		private BigDecimal r14_savings;
		private BigDecimal r14_notice_0to31;
		private BigDecimal r14_notice_32to88;
		private BigDecimal r14_fix_depo_91_day_depo;
		private BigDecimal r14_fix_depo_1to2;
		private BigDecimal r14_fix_depo_4to6;
		private BigDecimal r14_fix_depo_7to12;
		private BigDecimal r14_fix_depo_13to18;
		private BigDecimal r14_fix_depo_19to24;
		private BigDecimal r14_fix_depo_over24;
		private BigDecimal r14_cer_of_depo;
		private BigDecimal r14_total;
		private BigDecimal r14_pula_equivalent;
		private BigDecimal r14_avg_pula_equivalent;

		private String r15_foreign_curr_acc_by_curr;
		private BigDecimal r15_ex_rate_buy;
		private BigDecimal r15_ex_rate_mid;
		private BigDecimal r15_ex_rate_sell;
		private BigDecimal r15_current;
		private BigDecimal r15_call;
		private BigDecimal r15_savings;
		private BigDecimal r15_notice_0to31;
		private BigDecimal r15_notice_32to88;
		private BigDecimal r15_fix_depo_91_day_depo;
		private BigDecimal r15_fix_depo_1to2;
		private BigDecimal r15_fix_depo_4to6;
		private BigDecimal r15_fix_depo_7to12;
		private BigDecimal r15_fix_depo_13to18;
		private BigDecimal r15_fix_depo_19to24;
		private BigDecimal r15_fix_depo_over24;
		private BigDecimal r15_cer_of_depo;
		private BigDecimal r15_total;
		private BigDecimal r15_pula_equivalent;
		private BigDecimal r15_avg_pula_equivalent;

		private String r16_foreign_curr_acc_by_curr;
		private BigDecimal r16_ex_rate_buy;
		private BigDecimal r16_ex_rate_mid;
		private BigDecimal r16_ex_rate_sell;
		private BigDecimal r16_current;
		private BigDecimal r16_call;
		private BigDecimal r16_savings;
		private BigDecimal r16_notice_0to31;
		private BigDecimal r16_notice_32to88;
		private BigDecimal r16_fix_depo_91_day_depo;
		private BigDecimal r16_fix_depo_1to2;
		private BigDecimal r16_fix_depo_4to6;
		private BigDecimal r16_fix_depo_7to12;
		private BigDecimal r16_fix_depo_13to18;
		private BigDecimal r16_fix_depo_19to24;
		private BigDecimal r16_fix_depo_over24;
		private BigDecimal r16_cer_of_depo;
		private BigDecimal r16_total;
		private BigDecimal r16_pula_equivalent;
		private BigDecimal r16_avg_pula_equivalent;

		private String r17_foreign_curr_acc_by_curr;
		private BigDecimal r17_ex_rate_buy;
		private BigDecimal r17_ex_rate_mid;
		private BigDecimal r17_ex_rate_sell;
		private BigDecimal r17_current;
		private BigDecimal r17_call;
		private BigDecimal r17_savings;
		private BigDecimal r17_notice_0to31;
		private BigDecimal r17_notice_32to88;
		private BigDecimal r17_fix_depo_91_day_depo;
		private BigDecimal r17_fix_depo_1to2;
		private BigDecimal r17_fix_depo_4to6;
		private BigDecimal r17_fix_depo_7to12;
		private BigDecimal r17_fix_depo_13to18;
		private BigDecimal r17_fix_depo_19to24;
		private BigDecimal r17_fix_depo_over24;
		private BigDecimal r17_cer_of_depo;
		private BigDecimal r17_total;
		private BigDecimal r17_pula_equivalent;
		private BigDecimal r17_avg_pula_equivalent;

		private String r18_foreign_curr_acc_by_curr;
		private BigDecimal r18_ex_rate_buy;
		private BigDecimal r18_ex_rate_mid;
		private BigDecimal r18_ex_rate_sell;
		private BigDecimal r18_current;
		private BigDecimal r18_call;
		private BigDecimal r18_savings;
		private BigDecimal r18_notice_0to31;
		private BigDecimal r18_notice_32to88;
		private BigDecimal r18_fix_depo_91_day_depo;
		private BigDecimal r18_fix_depo_1to2;
		private BigDecimal r18_fix_depo_4to6;
		private BigDecimal r18_fix_depo_7to12;
		private BigDecimal r18_fix_depo_13to18;
		private BigDecimal r18_fix_depo_19to24;
		private BigDecimal r18_fix_depo_over24;
		private BigDecimal r18_cer_of_depo;
		private BigDecimal r18_total;
		private BigDecimal r18_pula_equivalent;
		private BigDecimal r18_avg_pula_equivalent;

		private BigDecimal r28_import;
		private BigDecimal r28_investment;
		private BigDecimal r28_other;

		private BigDecimal r29_import;
		private BigDecimal r29_investment;
		private BigDecimal r29_other;

		private BigDecimal r30_import;
		private BigDecimal r30_investment;
		private BigDecimal r30_other;

		private BigDecimal r31_import;
		private BigDecimal r31_investment;
		private BigDecimal r31_other;

		private BigDecimal r32_import;
		private BigDecimal r32_investment;
		private BigDecimal r32_other;

		private BigDecimal r33_import;
		private BigDecimal r33_investment;
		private BigDecimal r33_other;

		private BigDecimal r34_import;
		private BigDecimal r34_investment;
		private BigDecimal r34_other;

		private BigDecimal r28_residents;
		private BigDecimal r28_non_residents;

		private BigDecimal r29_residents;
		private BigDecimal r29_non_residents;

		private BigDecimal r30_residents;
		private BigDecimal r30_non_residents;

		private BigDecimal r31_residents;
		private BigDecimal r31_non_residents;

		private BigDecimal r32_residents;
		private BigDecimal r32_non_residents;

		private BigDecimal r33_residents;
		private BigDecimal r33_non_residents;

		private BigDecimal r34_residents;
		private BigDecimal r34_non_residents;
		@Id
		@Temporal(TemporalType.DATE)
		@Column(name = "REPORT_DATE")
		private Date reportDate;

		@Id
		@Column(name = "REPORT_VERSION")
		private BigDecimal reportVersion;

		@Column(name = "REPORT_RESUBDATE")
		@Temporal(TemporalType.TIMESTAMP)
		private Date reportResubDate;

		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public M_DEP3_Archival_Summary_Entity() {
			super();

		}

		public String getR11_foreign_curr_acc_by_curr() {
			return r11_foreign_curr_acc_by_curr;
		}

		public void setR11_foreign_curr_acc_by_curr(String r11_foreign_curr_acc_by_curr) {
			this.r11_foreign_curr_acc_by_curr = r11_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR11_ex_rate_buy() {
			return r11_ex_rate_buy;
		}

		public void setR11_ex_rate_buy(BigDecimal r11_ex_rate_buy) {
			this.r11_ex_rate_buy = r11_ex_rate_buy;
		}

		public BigDecimal getR11_ex_rate_mid() {
			return r11_ex_rate_mid;
		}

		public void setR11_ex_rate_mid(BigDecimal r11_ex_rate_mid) {
			this.r11_ex_rate_mid = r11_ex_rate_mid;
		}

		public BigDecimal getR11_ex_rate_sell() {
			return r11_ex_rate_sell;
		}

		public void setR11_ex_rate_sell(BigDecimal r11_ex_rate_sell) {
			this.r11_ex_rate_sell = r11_ex_rate_sell;
		}

		public BigDecimal getR11_current() {
			return r11_current;
		}

		public void setR11_current(BigDecimal r11_current) {
			this.r11_current = r11_current;
		}

		public BigDecimal getR11_call() {
			return r11_call;
		}

		public void setR11_call(BigDecimal r11_call) {
			this.r11_call = r11_call;
		}

		public BigDecimal getR11_savings() {
			return r11_savings;
		}

		public void setR11_savings(BigDecimal r11_savings) {
			this.r11_savings = r11_savings;
		}

		public BigDecimal getR11_notice_0to31() {
			return r11_notice_0to31;
		}

		public void setR11_notice_0to31(BigDecimal r11_notice_0to31) {
			this.r11_notice_0to31 = r11_notice_0to31;
		}

		public BigDecimal getR11_notice_32to88() {
			return r11_notice_32to88;
		}

		public void setR11_notice_32to88(BigDecimal r11_notice_32to88) {
			this.r11_notice_32to88 = r11_notice_32to88;
		}

		public BigDecimal getR11_fix_depo_91_day_depo() {
			return r11_fix_depo_91_day_depo;
		}

		public void setR11_fix_depo_91_day_depo(BigDecimal r11_fix_depo_91_day_depo) {
			this.r11_fix_depo_91_day_depo = r11_fix_depo_91_day_depo;
		}

		public BigDecimal getR11_fix_depo_1to2() {
			return r11_fix_depo_1to2;
		}

		public void setR11_fix_depo_1to2(BigDecimal r11_fix_depo_1to2) {
			this.r11_fix_depo_1to2 = r11_fix_depo_1to2;
		}

		public BigDecimal getR11_fix_depo_4to6() {
			return r11_fix_depo_4to6;
		}

		public void setR11_fix_depo_4to6(BigDecimal r11_fix_depo_4to6) {
			this.r11_fix_depo_4to6 = r11_fix_depo_4to6;
		}

		public BigDecimal getR11_fix_depo_7to12() {
			return r11_fix_depo_7to12;
		}

		public void setR11_fix_depo_7to12(BigDecimal r11_fix_depo_7to12) {
			this.r11_fix_depo_7to12 = r11_fix_depo_7to12;
		}

		public BigDecimal getR11_fix_depo_13to18() {
			return r11_fix_depo_13to18;
		}

		public void setR11_fix_depo_13to18(BigDecimal r11_fix_depo_13to18) {
			this.r11_fix_depo_13to18 = r11_fix_depo_13to18;
		}

		public BigDecimal getR11_fix_depo_19to24() {
			return r11_fix_depo_19to24;
		}

		public void setR11_fix_depo_19to24(BigDecimal r11_fix_depo_19to24) {
			this.r11_fix_depo_19to24 = r11_fix_depo_19to24;
		}

		public BigDecimal getR11_fix_depo_over24() {
			return r11_fix_depo_over24;
		}

		public void setR11_fix_depo_over24(BigDecimal r11_fix_depo_over24) {
			this.r11_fix_depo_over24 = r11_fix_depo_over24;
		}

		public BigDecimal getR11_cer_of_depo() {
			return r11_cer_of_depo;
		}

		public void setR11_cer_of_depo(BigDecimal r11_cer_of_depo) {
			this.r11_cer_of_depo = r11_cer_of_depo;
		}

		public BigDecimal getR11_total() {
			return r11_total;
		}

		public void setR11_total(BigDecimal r11_total) {
			this.r11_total = r11_total;
		}

		public BigDecimal getR11_pula_equivalent() {
			return r11_pula_equivalent;
		}

		public void setR11_pula_equivalent(BigDecimal r11_pula_equivalent) {
			this.r11_pula_equivalent = r11_pula_equivalent;
		}

		public BigDecimal getR11_avg_pula_equivalent() {
			return r11_avg_pula_equivalent;
		}

		public void setR11_avg_pula_equivalent(BigDecimal r11_avg_pula_equivalent) {
			this.r11_avg_pula_equivalent = r11_avg_pula_equivalent;
		}

		public String getR12_foreign_curr_acc_by_curr() {
			return r12_foreign_curr_acc_by_curr;
		}

		public void setR12_foreign_curr_acc_by_curr(String r12_foreign_curr_acc_by_curr) {
			this.r12_foreign_curr_acc_by_curr = r12_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR12_ex_rate_buy() {
			return r12_ex_rate_buy;
		}

		public void setR12_ex_rate_buy(BigDecimal r12_ex_rate_buy) {
			this.r12_ex_rate_buy = r12_ex_rate_buy;
		}

		public BigDecimal getR12_ex_rate_mid() {
			return r12_ex_rate_mid;
		}

		public void setR12_ex_rate_mid(BigDecimal r12_ex_rate_mid) {
			this.r12_ex_rate_mid = r12_ex_rate_mid;
		}

		public BigDecimal getR12_ex_rate_sell() {
			return r12_ex_rate_sell;
		}

		public void setR12_ex_rate_sell(BigDecimal r12_ex_rate_sell) {
			this.r12_ex_rate_sell = r12_ex_rate_sell;
		}

		public BigDecimal getR12_current() {
			return r12_current;
		}

		public void setR12_current(BigDecimal r12_current) {
			this.r12_current = r12_current;
		}

		public BigDecimal getR12_call() {
			return r12_call;
		}

		public void setR12_call(BigDecimal r12_call) {
			this.r12_call = r12_call;
		}

		public BigDecimal getR12_savings() {
			return r12_savings;
		}

		public void setR12_savings(BigDecimal r12_savings) {
			this.r12_savings = r12_savings;
		}

		public BigDecimal getR12_notice_0to31() {
			return r12_notice_0to31;
		}

		public void setR12_notice_0to31(BigDecimal r12_notice_0to31) {
			this.r12_notice_0to31 = r12_notice_0to31;
		}

		public BigDecimal getR12_notice_32to88() {
			return r12_notice_32to88;
		}

		public void setR12_notice_32to88(BigDecimal r12_notice_32to88) {
			this.r12_notice_32to88 = r12_notice_32to88;
		}

		public BigDecimal getR12_fix_depo_91_day_depo() {
			return r12_fix_depo_91_day_depo;
		}

		public void setR12_fix_depo_91_day_depo(BigDecimal r12_fix_depo_91_day_depo) {
			this.r12_fix_depo_91_day_depo = r12_fix_depo_91_day_depo;
		}

		public BigDecimal getR12_fix_depo_1to2() {
			return r12_fix_depo_1to2;
		}

		public void setR12_fix_depo_1to2(BigDecimal r12_fix_depo_1to2) {
			this.r12_fix_depo_1to2 = r12_fix_depo_1to2;
		}

		public BigDecimal getR12_fix_depo_4to6() {
			return r12_fix_depo_4to6;
		}

		public void setR12_fix_depo_4to6(BigDecimal r12_fix_depo_4to6) {
			this.r12_fix_depo_4to6 = r12_fix_depo_4to6;
		}

		public BigDecimal getR12_fix_depo_7to12() {
			return r12_fix_depo_7to12;
		}

		public void setR12_fix_depo_7to12(BigDecimal r12_fix_depo_7to12) {
			this.r12_fix_depo_7to12 = r12_fix_depo_7to12;
		}

		public BigDecimal getR12_fix_depo_13to18() {
			return r12_fix_depo_13to18;
		}

		public void setR12_fix_depo_13to18(BigDecimal r12_fix_depo_13to18) {
			this.r12_fix_depo_13to18 = r12_fix_depo_13to18;
		}

		public BigDecimal getR12_fix_depo_19to24() {
			return r12_fix_depo_19to24;
		}

		public void setR12_fix_depo_19to24(BigDecimal r12_fix_depo_19to24) {
			this.r12_fix_depo_19to24 = r12_fix_depo_19to24;
		}

		public BigDecimal getR12_fix_depo_over24() {
			return r12_fix_depo_over24;
		}

		public void setR12_fix_depo_over24(BigDecimal r12_fix_depo_over24) {
			this.r12_fix_depo_over24 = r12_fix_depo_over24;
		}

		public BigDecimal getR12_cer_of_depo() {
			return r12_cer_of_depo;
		}

		public void setR12_cer_of_depo(BigDecimal r12_cer_of_depo) {
			this.r12_cer_of_depo = r12_cer_of_depo;
		}

		public BigDecimal getR12_total() {
			return r12_total;
		}

		public void setR12_total(BigDecimal r12_total) {
			this.r12_total = r12_total;
		}

		public BigDecimal getR12_pula_equivalent() {
			return r12_pula_equivalent;
		}

		public void setR12_pula_equivalent(BigDecimal r12_pula_equivalent) {
			this.r12_pula_equivalent = r12_pula_equivalent;
		}

		public BigDecimal getR12_avg_pula_equivalent() {
			return r12_avg_pula_equivalent;
		}

		public void setR12_avg_pula_equivalent(BigDecimal r12_avg_pula_equivalent) {
			this.r12_avg_pula_equivalent = r12_avg_pula_equivalent;
		}

		public String getR13_foreign_curr_acc_by_curr() {
			return r13_foreign_curr_acc_by_curr;
		}

		public void setR13_foreign_curr_acc_by_curr(String r13_foreign_curr_acc_by_curr) {
			this.r13_foreign_curr_acc_by_curr = r13_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR13_ex_rate_buy() {
			return r13_ex_rate_buy;
		}

		public void setR13_ex_rate_buy(BigDecimal r13_ex_rate_buy) {
			this.r13_ex_rate_buy = r13_ex_rate_buy;
		}

		public BigDecimal getR13_ex_rate_mid() {
			return r13_ex_rate_mid;
		}

		public void setR13_ex_rate_mid(BigDecimal r13_ex_rate_mid) {
			this.r13_ex_rate_mid = r13_ex_rate_mid;
		}

		public BigDecimal getR13_ex_rate_sell() {
			return r13_ex_rate_sell;
		}

		public void setR13_ex_rate_sell(BigDecimal r13_ex_rate_sell) {
			this.r13_ex_rate_sell = r13_ex_rate_sell;
		}

		public BigDecimal getR13_current() {
			return r13_current;
		}

		public void setR13_current(BigDecimal r13_current) {
			this.r13_current = r13_current;
		}

		public BigDecimal getR13_call() {
			return r13_call;
		}

		public void setR13_call(BigDecimal r13_call) {
			this.r13_call = r13_call;
		}

		public BigDecimal getR13_savings() {
			return r13_savings;
		}

		public void setR13_savings(BigDecimal r13_savings) {
			this.r13_savings = r13_savings;
		}

		public BigDecimal getR13_notice_0to31() {
			return r13_notice_0to31;
		}

		public void setR13_notice_0to31(BigDecimal r13_notice_0to31) {
			this.r13_notice_0to31 = r13_notice_0to31;
		}

		public BigDecimal getR13_notice_32to88() {
			return r13_notice_32to88;
		}

		public void setR13_notice_32to88(BigDecimal r13_notice_32to88) {
			this.r13_notice_32to88 = r13_notice_32to88;
		}

		public BigDecimal getR13_fix_depo_91_day_depo() {
			return r13_fix_depo_91_day_depo;
		}

		public void setR13_fix_depo_91_day_depo(BigDecimal r13_fix_depo_91_day_depo) {
			this.r13_fix_depo_91_day_depo = r13_fix_depo_91_day_depo;
		}

		public BigDecimal getR13_fix_depo_1to2() {
			return r13_fix_depo_1to2;
		}

		public void setR13_fix_depo_1to2(BigDecimal r13_fix_depo_1to2) {
			this.r13_fix_depo_1to2 = r13_fix_depo_1to2;
		}

		public BigDecimal getR13_fix_depo_4to6() {
			return r13_fix_depo_4to6;
		}

		public void setR13_fix_depo_4to6(BigDecimal r13_fix_depo_4to6) {
			this.r13_fix_depo_4to6 = r13_fix_depo_4to6;
		}

		public BigDecimal getR13_fix_depo_7to12() {
			return r13_fix_depo_7to12;
		}

		public void setR13_fix_depo_7to12(BigDecimal r13_fix_depo_7to12) {
			this.r13_fix_depo_7to12 = r13_fix_depo_7to12;
		}

		public BigDecimal getR13_fix_depo_13to18() {
			return r13_fix_depo_13to18;
		}

		public void setR13_fix_depo_13to18(BigDecimal r13_fix_depo_13to18) {
			this.r13_fix_depo_13to18 = r13_fix_depo_13to18;
		}

		public BigDecimal getR13_fix_depo_19to24() {
			return r13_fix_depo_19to24;
		}

		public void setR13_fix_depo_19to24(BigDecimal r13_fix_depo_19to24) {
			this.r13_fix_depo_19to24 = r13_fix_depo_19to24;
		}

		public BigDecimal getR13_fix_depo_over24() {
			return r13_fix_depo_over24;
		}

		public void setR13_fix_depo_over24(BigDecimal r13_fix_depo_over24) {
			this.r13_fix_depo_over24 = r13_fix_depo_over24;
		}

		public BigDecimal getR13_cer_of_depo() {
			return r13_cer_of_depo;
		}

		public void setR13_cer_of_depo(BigDecimal r13_cer_of_depo) {
			this.r13_cer_of_depo = r13_cer_of_depo;
		}

		public BigDecimal getR13_total() {
			return r13_total;
		}

		public void setR13_total(BigDecimal r13_total) {
			this.r13_total = r13_total;
		}

		public BigDecimal getR13_pula_equivalent() {
			return r13_pula_equivalent;
		}

		public void setR13_pula_equivalent(BigDecimal r13_pula_equivalent) {
			this.r13_pula_equivalent = r13_pula_equivalent;
		}

		public BigDecimal getR13_avg_pula_equivalent() {
			return r13_avg_pula_equivalent;
		}

		public void setR13_avg_pula_equivalent(BigDecimal r13_avg_pula_equivalent) {
			this.r13_avg_pula_equivalent = r13_avg_pula_equivalent;
		}

		public String getR14_foreign_curr_acc_by_curr() {
			return r14_foreign_curr_acc_by_curr;
		}

		public void setR14_foreign_curr_acc_by_curr(String r14_foreign_curr_acc_by_curr) {
			this.r14_foreign_curr_acc_by_curr = r14_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR14_ex_rate_buy() {
			return r14_ex_rate_buy;
		}

		public void setR14_ex_rate_buy(BigDecimal r14_ex_rate_buy) {
			this.r14_ex_rate_buy = r14_ex_rate_buy;
		}

		public BigDecimal getR14_ex_rate_mid() {
			return r14_ex_rate_mid;
		}

		public void setR14_ex_rate_mid(BigDecimal r14_ex_rate_mid) {
			this.r14_ex_rate_mid = r14_ex_rate_mid;
		}

		public BigDecimal getR14_ex_rate_sell() {
			return r14_ex_rate_sell;
		}

		public void setR14_ex_rate_sell(BigDecimal r14_ex_rate_sell) {
			this.r14_ex_rate_sell = r14_ex_rate_sell;
		}

		public BigDecimal getR14_current() {
			return r14_current;
		}

		public void setR14_current(BigDecimal r14_current) {
			this.r14_current = r14_current;
		}

		public BigDecimal getR14_call() {
			return r14_call;
		}

		public void setR14_call(BigDecimal r14_call) {
			this.r14_call = r14_call;
		}

		public BigDecimal getR14_savings() {
			return r14_savings;
		}

		public void setR14_savings(BigDecimal r14_savings) {
			this.r14_savings = r14_savings;
		}

		public BigDecimal getR14_notice_0to31() {
			return r14_notice_0to31;
		}

		public void setR14_notice_0to31(BigDecimal r14_notice_0to31) {
			this.r14_notice_0to31 = r14_notice_0to31;
		}

		public BigDecimal getR14_notice_32to88() {
			return r14_notice_32to88;
		}

		public void setR14_notice_32to88(BigDecimal r14_notice_32to88) {
			this.r14_notice_32to88 = r14_notice_32to88;
		}

		public BigDecimal getR14_fix_depo_91_day_depo() {
			return r14_fix_depo_91_day_depo;
		}

		public void setR14_fix_depo_91_day_depo(BigDecimal r14_fix_depo_91_day_depo) {
			this.r14_fix_depo_91_day_depo = r14_fix_depo_91_day_depo;
		}

		public BigDecimal getR14_fix_depo_1to2() {
			return r14_fix_depo_1to2;
		}

		public void setR14_fix_depo_1to2(BigDecimal r14_fix_depo_1to2) {
			this.r14_fix_depo_1to2 = r14_fix_depo_1to2;
		}

		public BigDecimal getR14_fix_depo_4to6() {
			return r14_fix_depo_4to6;
		}

		public void setR14_fix_depo_4to6(BigDecimal r14_fix_depo_4to6) {
			this.r14_fix_depo_4to6 = r14_fix_depo_4to6;
		}

		public BigDecimal getR14_fix_depo_7to12() {
			return r14_fix_depo_7to12;
		}

		public void setR14_fix_depo_7to12(BigDecimal r14_fix_depo_7to12) {
			this.r14_fix_depo_7to12 = r14_fix_depo_7to12;
		}

		public BigDecimal getR14_fix_depo_13to18() {
			return r14_fix_depo_13to18;
		}

		public void setR14_fix_depo_13to18(BigDecimal r14_fix_depo_13to18) {
			this.r14_fix_depo_13to18 = r14_fix_depo_13to18;
		}

		public BigDecimal getR14_fix_depo_19to24() {
			return r14_fix_depo_19to24;
		}

		public void setR14_fix_depo_19to24(BigDecimal r14_fix_depo_19to24) {
			this.r14_fix_depo_19to24 = r14_fix_depo_19to24;
		}

		public BigDecimal getR14_fix_depo_over24() {
			return r14_fix_depo_over24;
		}

		public void setR14_fix_depo_over24(BigDecimal r14_fix_depo_over24) {
			this.r14_fix_depo_over24 = r14_fix_depo_over24;
		}

		public BigDecimal getR14_cer_of_depo() {
			return r14_cer_of_depo;
		}

		public void setR14_cer_of_depo(BigDecimal r14_cer_of_depo) {
			this.r14_cer_of_depo = r14_cer_of_depo;
		}

		public BigDecimal getR14_total() {
			return r14_total;
		}

		public void setR14_total(BigDecimal r14_total) {
			this.r14_total = r14_total;
		}

		public BigDecimal getR14_pula_equivalent() {
			return r14_pula_equivalent;
		}

		public void setR14_pula_equivalent(BigDecimal r14_pula_equivalent) {
			this.r14_pula_equivalent = r14_pula_equivalent;
		}

		public BigDecimal getR14_avg_pula_equivalent() {
			return r14_avg_pula_equivalent;
		}

		public void setR14_avg_pula_equivalent(BigDecimal r14_avg_pula_equivalent) {
			this.r14_avg_pula_equivalent = r14_avg_pula_equivalent;
		}

		public String getR15_foreign_curr_acc_by_curr() {
			return r15_foreign_curr_acc_by_curr;
		}

		public void setR15_foreign_curr_acc_by_curr(String r15_foreign_curr_acc_by_curr) {
			this.r15_foreign_curr_acc_by_curr = r15_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR15_ex_rate_buy() {
			return r15_ex_rate_buy;
		}

		public void setR15_ex_rate_buy(BigDecimal r15_ex_rate_buy) {
			this.r15_ex_rate_buy = r15_ex_rate_buy;
		}

		public BigDecimal getR15_ex_rate_mid() {
			return r15_ex_rate_mid;
		}

		public void setR15_ex_rate_mid(BigDecimal r15_ex_rate_mid) {
			this.r15_ex_rate_mid = r15_ex_rate_mid;
		}

		public BigDecimal getR15_ex_rate_sell() {
			return r15_ex_rate_sell;
		}

		public void setR15_ex_rate_sell(BigDecimal r15_ex_rate_sell) {
			this.r15_ex_rate_sell = r15_ex_rate_sell;
		}

		public BigDecimal getR15_current() {
			return r15_current;
		}

		public void setR15_current(BigDecimal r15_current) {
			this.r15_current = r15_current;
		}

		public BigDecimal getR15_call() {
			return r15_call;
		}

		public void setR15_call(BigDecimal r15_call) {
			this.r15_call = r15_call;
		}

		public BigDecimal getR15_savings() {
			return r15_savings;
		}

		public void setR15_savings(BigDecimal r15_savings) {
			this.r15_savings = r15_savings;
		}

		public BigDecimal getR15_notice_0to31() {
			return r15_notice_0to31;
		}

		public void setR15_notice_0to31(BigDecimal r15_notice_0to31) {
			this.r15_notice_0to31 = r15_notice_0to31;
		}

		public BigDecimal getR15_notice_32to88() {
			return r15_notice_32to88;
		}

		public void setR15_notice_32to88(BigDecimal r15_notice_32to88) {
			this.r15_notice_32to88 = r15_notice_32to88;
		}

		public BigDecimal getR15_fix_depo_91_day_depo() {
			return r15_fix_depo_91_day_depo;
		}

		public void setR15_fix_depo_91_day_depo(BigDecimal r15_fix_depo_91_day_depo) {
			this.r15_fix_depo_91_day_depo = r15_fix_depo_91_day_depo;
		}

		public BigDecimal getR15_fix_depo_1to2() {
			return r15_fix_depo_1to2;
		}

		public void setR15_fix_depo_1to2(BigDecimal r15_fix_depo_1to2) {
			this.r15_fix_depo_1to2 = r15_fix_depo_1to2;
		}

		public BigDecimal getR15_fix_depo_4to6() {
			return r15_fix_depo_4to6;
		}

		public void setR15_fix_depo_4to6(BigDecimal r15_fix_depo_4to6) {
			this.r15_fix_depo_4to6 = r15_fix_depo_4to6;
		}

		public BigDecimal getR15_fix_depo_7to12() {
			return r15_fix_depo_7to12;
		}

		public void setR15_fix_depo_7to12(BigDecimal r15_fix_depo_7to12) {
			this.r15_fix_depo_7to12 = r15_fix_depo_7to12;
		}

		public BigDecimal getR15_fix_depo_13to18() {
			return r15_fix_depo_13to18;
		}

		public void setR15_fix_depo_13to18(BigDecimal r15_fix_depo_13to18) {
			this.r15_fix_depo_13to18 = r15_fix_depo_13to18;
		}

		public BigDecimal getR15_fix_depo_19to24() {
			return r15_fix_depo_19to24;
		}

		public void setR15_fix_depo_19to24(BigDecimal r15_fix_depo_19to24) {
			this.r15_fix_depo_19to24 = r15_fix_depo_19to24;
		}

		public BigDecimal getR15_fix_depo_over24() {
			return r15_fix_depo_over24;
		}

		public void setR15_fix_depo_over24(BigDecimal r15_fix_depo_over24) {
			this.r15_fix_depo_over24 = r15_fix_depo_over24;
		}

		public BigDecimal getR15_cer_of_depo() {
			return r15_cer_of_depo;
		}

		public void setR15_cer_of_depo(BigDecimal r15_cer_of_depo) {
			this.r15_cer_of_depo = r15_cer_of_depo;
		}

		public BigDecimal getR15_total() {
			return r15_total;
		}

		public void setR15_total(BigDecimal r15_total) {
			this.r15_total = r15_total;
		}

		public BigDecimal getR15_pula_equivalent() {
			return r15_pula_equivalent;
		}

		public void setR15_pula_equivalent(BigDecimal r15_pula_equivalent) {
			this.r15_pula_equivalent = r15_pula_equivalent;
		}

		public BigDecimal getR15_avg_pula_equivalent() {
			return r15_avg_pula_equivalent;
		}

		public void setR15_avg_pula_equivalent(BigDecimal r15_avg_pula_equivalent) {
			this.r15_avg_pula_equivalent = r15_avg_pula_equivalent;
		}

		public String getR16_foreign_curr_acc_by_curr() {
			return r16_foreign_curr_acc_by_curr;
		}

		public void setR16_foreign_curr_acc_by_curr(String r16_foreign_curr_acc_by_curr) {
			this.r16_foreign_curr_acc_by_curr = r16_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR16_ex_rate_buy() {
			return r16_ex_rate_buy;
		}

		public void setR16_ex_rate_buy(BigDecimal r16_ex_rate_buy) {
			this.r16_ex_rate_buy = r16_ex_rate_buy;
		}

		public BigDecimal getR16_ex_rate_mid() {
			return r16_ex_rate_mid;
		}

		public void setR16_ex_rate_mid(BigDecimal r16_ex_rate_mid) {
			this.r16_ex_rate_mid = r16_ex_rate_mid;
		}

		public BigDecimal getR16_ex_rate_sell() {
			return r16_ex_rate_sell;
		}

		public void setR16_ex_rate_sell(BigDecimal r16_ex_rate_sell) {
			this.r16_ex_rate_sell = r16_ex_rate_sell;
		}

		public BigDecimal getR16_current() {
			return r16_current;
		}

		public void setR16_current(BigDecimal r16_current) {
			this.r16_current = r16_current;
		}

		public BigDecimal getR16_call() {
			return r16_call;
		}

		public void setR16_call(BigDecimal r16_call) {
			this.r16_call = r16_call;
		}

		public BigDecimal getR16_savings() {
			return r16_savings;
		}

		public void setR16_savings(BigDecimal r16_savings) {
			this.r16_savings = r16_savings;
		}

		public BigDecimal getR16_notice_0to31() {
			return r16_notice_0to31;
		}

		public void setR16_notice_0to31(BigDecimal r16_notice_0to31) {
			this.r16_notice_0to31 = r16_notice_0to31;
		}

		public BigDecimal getR16_notice_32to88() {
			return r16_notice_32to88;
		}

		public void setR16_notice_32to88(BigDecimal r16_notice_32to88) {
			this.r16_notice_32to88 = r16_notice_32to88;
		}

		public BigDecimal getR16_fix_depo_91_day_depo() {
			return r16_fix_depo_91_day_depo;
		}

		public void setR16_fix_depo_91_day_depo(BigDecimal r16_fix_depo_91_day_depo) {
			this.r16_fix_depo_91_day_depo = r16_fix_depo_91_day_depo;
		}

		public BigDecimal getR16_fix_depo_1to2() {
			return r16_fix_depo_1to2;
		}

		public void setR16_fix_depo_1to2(BigDecimal r16_fix_depo_1to2) {
			this.r16_fix_depo_1to2 = r16_fix_depo_1to2;
		}

		public BigDecimal getR16_fix_depo_4to6() {
			return r16_fix_depo_4to6;
		}

		public void setR16_fix_depo_4to6(BigDecimal r16_fix_depo_4to6) {
			this.r16_fix_depo_4to6 = r16_fix_depo_4to6;
		}

		public BigDecimal getR16_fix_depo_7to12() {
			return r16_fix_depo_7to12;
		}

		public void setR16_fix_depo_7to12(BigDecimal r16_fix_depo_7to12) {
			this.r16_fix_depo_7to12 = r16_fix_depo_7to12;
		}

		public BigDecimal getR16_fix_depo_13to18() {
			return r16_fix_depo_13to18;
		}

		public void setR16_fix_depo_13to18(BigDecimal r16_fix_depo_13to18) {
			this.r16_fix_depo_13to18 = r16_fix_depo_13to18;
		}

		public BigDecimal getR16_fix_depo_19to24() {
			return r16_fix_depo_19to24;
		}

		public void setR16_fix_depo_19to24(BigDecimal r16_fix_depo_19to24) {
			this.r16_fix_depo_19to24 = r16_fix_depo_19to24;
		}

		public BigDecimal getR16_fix_depo_over24() {
			return r16_fix_depo_over24;
		}

		public void setR16_fix_depo_over24(BigDecimal r16_fix_depo_over24) {
			this.r16_fix_depo_over24 = r16_fix_depo_over24;
		}

		public BigDecimal getR16_cer_of_depo() {
			return r16_cer_of_depo;
		}

		public void setR16_cer_of_depo(BigDecimal r16_cer_of_depo) {
			this.r16_cer_of_depo = r16_cer_of_depo;
		}

		public BigDecimal getR16_total() {
			return r16_total;
		}

		public void setR16_total(BigDecimal r16_total) {
			this.r16_total = r16_total;
		}

		public BigDecimal getR16_pula_equivalent() {
			return r16_pula_equivalent;
		}

		public void setR16_pula_equivalent(BigDecimal r16_pula_equivalent) {
			this.r16_pula_equivalent = r16_pula_equivalent;
		}

		public BigDecimal getR16_avg_pula_equivalent() {
			return r16_avg_pula_equivalent;
		}

		public void setR16_avg_pula_equivalent(BigDecimal r16_avg_pula_equivalent) {
			this.r16_avg_pula_equivalent = r16_avg_pula_equivalent;
		}

		public String getR17_foreign_curr_acc_by_curr() {
			return r17_foreign_curr_acc_by_curr;
		}

		public void setR17_foreign_curr_acc_by_curr(String r17_foreign_curr_acc_by_curr) {
			this.r17_foreign_curr_acc_by_curr = r17_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR17_ex_rate_buy() {
			return r17_ex_rate_buy;
		}

		public void setR17_ex_rate_buy(BigDecimal r17_ex_rate_buy) {
			this.r17_ex_rate_buy = r17_ex_rate_buy;
		}

		public BigDecimal getR17_ex_rate_mid() {
			return r17_ex_rate_mid;
		}

		public void setR17_ex_rate_mid(BigDecimal r17_ex_rate_mid) {
			this.r17_ex_rate_mid = r17_ex_rate_mid;
		}

		public BigDecimal getR17_ex_rate_sell() {
			return r17_ex_rate_sell;
		}

		public void setR17_ex_rate_sell(BigDecimal r17_ex_rate_sell) {
			this.r17_ex_rate_sell = r17_ex_rate_sell;
		}

		public BigDecimal getR17_current() {
			return r17_current;
		}

		public void setR17_current(BigDecimal r17_current) {
			this.r17_current = r17_current;
		}

		public BigDecimal getR17_call() {
			return r17_call;
		}

		public void setR17_call(BigDecimal r17_call) {
			this.r17_call = r17_call;
		}

		public BigDecimal getR17_savings() {
			return r17_savings;
		}

		public void setR17_savings(BigDecimal r17_savings) {
			this.r17_savings = r17_savings;
		}

		public BigDecimal getR17_notice_0to31() {
			return r17_notice_0to31;
		}

		public void setR17_notice_0to31(BigDecimal r17_notice_0to31) {
			this.r17_notice_0to31 = r17_notice_0to31;
		}

		public BigDecimal getR17_notice_32to88() {
			return r17_notice_32to88;
		}

		public void setR17_notice_32to88(BigDecimal r17_notice_32to88) {
			this.r17_notice_32to88 = r17_notice_32to88;
		}

		public BigDecimal getR17_fix_depo_91_day_depo() {
			return r17_fix_depo_91_day_depo;
		}

		public void setR17_fix_depo_91_day_depo(BigDecimal r17_fix_depo_91_day_depo) {
			this.r17_fix_depo_91_day_depo = r17_fix_depo_91_day_depo;
		}

		public BigDecimal getR17_fix_depo_1to2() {
			return r17_fix_depo_1to2;
		}

		public void setR17_fix_depo_1to2(BigDecimal r17_fix_depo_1to2) {
			this.r17_fix_depo_1to2 = r17_fix_depo_1to2;
		}

		public BigDecimal getR17_fix_depo_4to6() {
			return r17_fix_depo_4to6;
		}

		public void setR17_fix_depo_4to6(BigDecimal r17_fix_depo_4to6) {
			this.r17_fix_depo_4to6 = r17_fix_depo_4to6;
		}

		public BigDecimal getR17_fix_depo_7to12() {
			return r17_fix_depo_7to12;
		}

		public void setR17_fix_depo_7to12(BigDecimal r17_fix_depo_7to12) {
			this.r17_fix_depo_7to12 = r17_fix_depo_7to12;
		}

		public BigDecimal getR17_fix_depo_13to18() {
			return r17_fix_depo_13to18;
		}

		public void setR17_fix_depo_13to18(BigDecimal r17_fix_depo_13to18) {
			this.r17_fix_depo_13to18 = r17_fix_depo_13to18;
		}

		public BigDecimal getR17_fix_depo_19to24() {
			return r17_fix_depo_19to24;
		}

		public void setR17_fix_depo_19to24(BigDecimal r17_fix_depo_19to24) {
			this.r17_fix_depo_19to24 = r17_fix_depo_19to24;
		}

		public BigDecimal getR17_fix_depo_over24() {
			return r17_fix_depo_over24;
		}

		public void setR17_fix_depo_over24(BigDecimal r17_fix_depo_over24) {
			this.r17_fix_depo_over24 = r17_fix_depo_over24;
		}

		public BigDecimal getR17_cer_of_depo() {
			return r17_cer_of_depo;
		}

		public void setR17_cer_of_depo(BigDecimal r17_cer_of_depo) {
			this.r17_cer_of_depo = r17_cer_of_depo;
		}

		public BigDecimal getR17_total() {
			return r17_total;
		}

		public void setR17_total(BigDecimal r17_total) {
			this.r17_total = r17_total;
		}

		public BigDecimal getR17_pula_equivalent() {
			return r17_pula_equivalent;
		}

		public void setR17_pula_equivalent(BigDecimal r17_pula_equivalent) {
			this.r17_pula_equivalent = r17_pula_equivalent;
		}

		public BigDecimal getR17_avg_pula_equivalent() {
			return r17_avg_pula_equivalent;
		}

		public void setR17_avg_pula_equivalent(BigDecimal r17_avg_pula_equivalent) {
			this.r17_avg_pula_equivalent = r17_avg_pula_equivalent;
		}

		public String getR18_foreign_curr_acc_by_curr() {
			return r18_foreign_curr_acc_by_curr;
		}

		public void setR18_foreign_curr_acc_by_curr(String r18_foreign_curr_acc_by_curr) {
			this.r18_foreign_curr_acc_by_curr = r18_foreign_curr_acc_by_curr;
		}

		public BigDecimal getR18_ex_rate_buy() {
			return r18_ex_rate_buy;
		}

		public void setR18_ex_rate_buy(BigDecimal r18_ex_rate_buy) {
			this.r18_ex_rate_buy = r18_ex_rate_buy;
		}

		public BigDecimal getR18_ex_rate_mid() {
			return r18_ex_rate_mid;
		}

		public void setR18_ex_rate_mid(BigDecimal r18_ex_rate_mid) {
			this.r18_ex_rate_mid = r18_ex_rate_mid;
		}

		public BigDecimal getR18_ex_rate_sell() {
			return r18_ex_rate_sell;
		}

		public void setR18_ex_rate_sell(BigDecimal r18_ex_rate_sell) {
			this.r18_ex_rate_sell = r18_ex_rate_sell;
		}

		public BigDecimal getR18_current() {
			return r18_current;
		}

		public void setR18_current(BigDecimal r18_current) {
			this.r18_current = r18_current;
		}

		public BigDecimal getR18_call() {
			return r18_call;
		}

		public void setR18_call(BigDecimal r18_call) {
			this.r18_call = r18_call;
		}

		public BigDecimal getR18_savings() {
			return r18_savings;
		}

		public void setR18_savings(BigDecimal r18_savings) {
			this.r18_savings = r18_savings;
		}

		public BigDecimal getR18_notice_0to31() {
			return r18_notice_0to31;
		}

		public void setR18_notice_0to31(BigDecimal r18_notice_0to31) {
			this.r18_notice_0to31 = r18_notice_0to31;
		}

		public BigDecimal getR18_notice_32to88() {
			return r18_notice_32to88;
		}

		public void setR18_notice_32to88(BigDecimal r18_notice_32to88) {
			this.r18_notice_32to88 = r18_notice_32to88;
		}

		public BigDecimal getR18_fix_depo_91_day_depo() {
			return r18_fix_depo_91_day_depo;
		}

		public void setR18_fix_depo_91_day_depo(BigDecimal r18_fix_depo_91_day_depo) {
			this.r18_fix_depo_91_day_depo = r18_fix_depo_91_day_depo;
		}

		public BigDecimal getR18_fix_depo_1to2() {
			return r18_fix_depo_1to2;
		}

		public void setR18_fix_depo_1to2(BigDecimal r18_fix_depo_1to2) {
			this.r18_fix_depo_1to2 = r18_fix_depo_1to2;
		}

		public BigDecimal getR18_fix_depo_4to6() {
			return r18_fix_depo_4to6;
		}

		public void setR18_fix_depo_4to6(BigDecimal r18_fix_depo_4to6) {
			this.r18_fix_depo_4to6 = r18_fix_depo_4to6;
		}

		public BigDecimal getR18_fix_depo_7to12() {
			return r18_fix_depo_7to12;
		}

		public void setR18_fix_depo_7to12(BigDecimal r18_fix_depo_7to12) {
			this.r18_fix_depo_7to12 = r18_fix_depo_7to12;
		}

		public BigDecimal getR18_fix_depo_13to18() {
			return r18_fix_depo_13to18;
		}

		public void setR18_fix_depo_13to18(BigDecimal r18_fix_depo_13to18) {
			this.r18_fix_depo_13to18 = r18_fix_depo_13to18;
		}

		public BigDecimal getR18_fix_depo_19to24() {
			return r18_fix_depo_19to24;
		}

		public void setR18_fix_depo_19to24(BigDecimal r18_fix_depo_19to24) {
			this.r18_fix_depo_19to24 = r18_fix_depo_19to24;
		}

		public BigDecimal getR18_fix_depo_over24() {
			return r18_fix_depo_over24;
		}

		public void setR18_fix_depo_over24(BigDecimal r18_fix_depo_over24) {
			this.r18_fix_depo_over24 = r18_fix_depo_over24;
		}

		public BigDecimal getR18_cer_of_depo() {
			return r18_cer_of_depo;
		}

		public void setR18_cer_of_depo(BigDecimal r18_cer_of_depo) {
			this.r18_cer_of_depo = r18_cer_of_depo;
		}

		public BigDecimal getR18_total() {
			return r18_total;
		}

		public void setR18_total(BigDecimal r18_total) {
			this.r18_total = r18_total;
		}

		public BigDecimal getR18_pula_equivalent() {
			return r18_pula_equivalent;
		}

		public void setR18_pula_equivalent(BigDecimal r18_pula_equivalent) {
			this.r18_pula_equivalent = r18_pula_equivalent;
		}

		public BigDecimal getR18_avg_pula_equivalent() {
			return r18_avg_pula_equivalent;
		}

		public void setR18_avg_pula_equivalent(BigDecimal r18_avg_pula_equivalent) {
			this.r18_avg_pula_equivalent = r18_avg_pula_equivalent;
		}

		public Date getReportDate() {
			return reportDate;
		}

		public void setReportDate(Date reportDate) {
			this.reportDate = reportDate;
		}

		public BigDecimal getReportVersion() {
			return reportVersion;
		}

		public void setReportVersion(BigDecimal reportVersion) {
			this.reportVersion = reportVersion;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}

		public BigDecimal getR28_import() {
			return r28_import;
		}

		public void setR28_import(BigDecimal r28_import) {
			this.r28_import = r28_import;
		}

		public BigDecimal getR28_investment() {
			return r28_investment;
		}

		public void setR28_investment(BigDecimal r28_investment) {
			this.r28_investment = r28_investment;
		}

		public BigDecimal getR28_other() {
			return r28_other;
		}

		public void setR28_other(BigDecimal r28_other) {
			this.r28_other = r28_other;
		}

		public BigDecimal getR29_import() {
			return r29_import;
		}

		public void setR29_import(BigDecimal r29_import) {
			this.r29_import = r29_import;
		}

		public BigDecimal getR29_investment() {
			return r29_investment;
		}

		public void setR29_investment(BigDecimal r29_investment) {
			this.r29_investment = r29_investment;
		}

		public BigDecimal getR29_other() {
			return r29_other;
		}

		public void setR29_other(BigDecimal r29_other) {
			this.r29_other = r29_other;
		}

		public BigDecimal getR30_import() {
			return r30_import;
		}

		public void setR30_import(BigDecimal r30_import) {
			this.r30_import = r30_import;
		}

		public BigDecimal getR30_investment() {
			return r30_investment;
		}

		public void setR30_investment(BigDecimal r30_investment) {
			this.r30_investment = r30_investment;
		}

		public BigDecimal getR30_other() {
			return r30_other;
		}

		public void setR30_other(BigDecimal r30_other) {
			this.r30_other = r30_other;
		}

		public BigDecimal getR31_import() {
			return r31_import;
		}

		public void setR31_import(BigDecimal r31_import) {
			this.r31_import = r31_import;
		}

		public BigDecimal getR31_investment() {
			return r31_investment;
		}

		public void setR31_investment(BigDecimal r31_investment) {
			this.r31_investment = r31_investment;
		}

		public BigDecimal getR31_other() {
			return r31_other;
		}

		public void setR31_other(BigDecimal r31_other) {
			this.r31_other = r31_other;
		}

		public BigDecimal getR32_import() {
			return r32_import;
		}

		public void setR32_import(BigDecimal r32_import) {
			this.r32_import = r32_import;
		}

		public BigDecimal getR32_investment() {
			return r32_investment;
		}

		public void setR32_investment(BigDecimal r32_investment) {
			this.r32_investment = r32_investment;
		}

		public BigDecimal getR32_other() {
			return r32_other;
		}

		public void setR32_other(BigDecimal r32_other) {
			this.r32_other = r32_other;
		}

		public BigDecimal getR33_import() {
			return r33_import;
		}

		public void setR33_import(BigDecimal r33_import) {
			this.r33_import = r33_import;
		}

		public BigDecimal getR33_investment() {
			return r33_investment;
		}

		public void setR33_investment(BigDecimal r33_investment) {
			this.r33_investment = r33_investment;
		}

		public BigDecimal getR33_other() {
			return r33_other;
		}

		public void setR33_other(BigDecimal r33_other) {
			this.r33_other = r33_other;
		}

		public BigDecimal getR34_import() {
			return r34_import;
		}

		public void setR34_import(BigDecimal r34_import) {
			this.r34_import = r34_import;
		}

		public BigDecimal getR34_investment() {
			return r34_investment;
		}

		public void setR34_investment(BigDecimal r34_investment) {
			this.r34_investment = r34_investment;
		}

		public BigDecimal getR34_other() {
			return r34_other;
		}

		public void setR34_other(BigDecimal r34_other) {
			this.r34_other = r34_other;
		}

		public BigDecimal getR28_residents() {
			return r28_residents;
		}

		public void setR28_residents(BigDecimal r28_residents) {
			this.r28_residents = r28_residents;
		}

		public BigDecimal getR28_non_residents() {
			return r28_non_residents;
		}

		public void setR28_non_residents(BigDecimal r28_non_residents) {
			this.r28_non_residents = r28_non_residents;
		}

		public BigDecimal getR29_residents() {
			return r29_residents;
		}

		public void setR29_residents(BigDecimal r29_residents) {
			this.r29_residents = r29_residents;
		}

		public BigDecimal getR29_non_residents() {
			return r29_non_residents;
		}

		public void setR29_non_residents(BigDecimal r29_non_residents) {
			this.r29_non_residents = r29_non_residents;
		}

		public BigDecimal getR30_residents() {
			return r30_residents;
		}

		public void setR30_residents(BigDecimal r30_residents) {
			this.r30_residents = r30_residents;
		}

		public BigDecimal getR30_non_residents() {
			return r30_non_residents;
		}

		public void setR30_non_residents(BigDecimal r30_non_residents) {
			this.r30_non_residents = r30_non_residents;
		}

		public BigDecimal getR31_residents() {
			return r31_residents;
		}

		public void setR31_residents(BigDecimal r31_residents) {
			this.r31_residents = r31_residents;
		}

		public BigDecimal getR31_non_residents() {
			return r31_non_residents;
		}

		public void setR31_non_residents(BigDecimal r31_non_residents) {
			this.r31_non_residents = r31_non_residents;
		}

		public BigDecimal getR32_residents() {
			return r32_residents;
		}

		public void setR32_residents(BigDecimal r32_residents) {
			this.r32_residents = r32_residents;
		}

		public BigDecimal getR32_non_residents() {
			return r32_non_residents;
		}

		public void setR32_non_residents(BigDecimal r32_non_residents) {
			this.r32_non_residents = r32_non_residents;
		}

		public BigDecimal getR33_residents() {
			return r33_residents;
		}

		public void setR33_residents(BigDecimal r33_residents) {
			this.r33_residents = r33_residents;
		}

		public BigDecimal getR33_non_residents() {
			return r33_non_residents;
		}

		public void setR33_non_residents(BigDecimal r33_non_residents) {
			this.r33_non_residents = r33_non_residents;
		}

		public BigDecimal getR34_residents() {
			return r34_residents;
		}

		public void setR34_residents(BigDecimal r34_residents) {
			this.r34_residents = r34_residents;
		}

		public BigDecimal getR34_non_residents() {
			return r34_non_residents;
		}

		public void setR34_non_residents(BigDecimal r34_non_residents) {
			this.r34_non_residents = r34_non_residents;
		}

		public Date getReportResubDate() {
			return reportResubDate;
		}

		public void setReportResubDate(Date reportResubDate) {
			this.reportResubDate = reportResubDate;
		}

	}

	// ------------------------------
	// ENTITY: BRRS_M_DEP3_ARCHIVALTABLE_DETAIL
	// ------------------------------
	public static class M_DEP3_Archival_Detail_Entity {

		@Column(name = "CUST_ID")
		private String custId;

		@Id
		@Column(name = "ACCT_NUMBER")
		private String acctNumber;

		@Column(name = "ACCT_NAME")
		private String acctName;

		@Column(name = "DATA_TYPE")
		private String dataType;

		@Column(name = "REPORT_LABEL")
		private String reportLabel;

		@Column(name = "REPORT_ADDL_CRITERIA_1")
		private String reportAddlCriteria1;

		@Column(name = "REPORT_REMARKS")
		private String reportRemarks;

		@Column(name = "MODIFICATION_REMARKS")
		private String modificationRemarks;

		@Column(name = "DATA_ENTRY_VERSION")
		private String dataEntryVersion;

		@Column(name = "ACCT_BALANCE_IN_PULA")
		private BigDecimal acctBalanceInpula;

		@Column(name = "REPORT_DATE")
		private Date reportDate;

		@Column(name = "REPORT_NAME")
		private String reportName;

		@Column(name = "CREATE_USER")
		private String createUser;

		@Column(name = "CREATE_TIME")
		private Date createTime;

		@Column(name = "MODIFY_USER")
		private String modifyUser;

		@Column(name = "MODIFY_TIME")
		private Date modifyTime;

		@Column(name = "VERIFY_USER")
		private String verifyUser;

		@Column(name = "VERIFY_TIME")
		private Date verifyTime;

		@Column(name = "ENTITY_FLG")
		private String entityFlg;

		@Column(name = "MODIFY_FLG")
		private String modifyFlg;

		@Column(name = "DEL_FLG")
		private String delFlg;

		@Column(name = "CCY")
		private String ccy;

		@Column(name = "SEGMENT")
		private String segment;

		@Column(name = "TYPE")
		private String type;

		@Column(name = "MAT_BUCK_1")
		private String matBuck1;

		@Column(name = "EX_RATE_BUY")
		private BigDecimal exRateBuy;

		@Column(name = "EX_RATE_SELL")
		private BigDecimal exRateSell;

		@Column(name = "NOTICE_0TO31")
		private BigDecimal notice0to31;

		@Column(name = "NOTICE_32TO88")
		private BigDecimal notice32to88;

		@Column(name = "CER_OF_DEPO")
		private BigDecimal cerOfDepo;

		@Column(name = "IMPORT")
		private BigDecimal importValue; // 'import' is Java keyword

		@Column(name = "INVESTMENT")
		private BigDecimal investment;

		@Column(name = "OTHER")
		private BigDecimal other;

		@Column(name = "RESIDENTS")
		private BigDecimal residents;

		@Column(name = "NON_RESIDENTS")
		private BigDecimal nonResidents;

		@Column(name = "SNO")
		private Long sno;

		@Column(name = "REPORT_CODE")
		private String reportCode;

		public M_DEP3_Archival_Detail_Entity() {
			super();
			// TODO Auto-generated constructor stub
		}

		public String getCustId() {
			return custId;
		}

		public void setCustId(String custId) {
			this.custId = custId;
		}

		public String getAcctNumber() {
			return acctNumber;
		}

		public void setAcctNumber(String acctNumber) {
			this.acctNumber = acctNumber;
		}

		public String getAcctName() {
			return acctName;
		}

		public void setAcctName(String acctName) {
			this.acctName = acctName;
		}

		public String getDataType() {
			return dataType;
		}

		public void setDataType(String dataType) {
			this.dataType = dataType;
		}

		public String getReportLabel() {
			return reportLabel;
		}

		public void setReportLabel(String reportLabel) {
			this.reportLabel = reportLabel;
		}

		public String getReportAddlCriteria1() {
			return reportAddlCriteria1;
		}

		public void setReportAddlCriteria1(String reportAddlCriteria1) {
			this.reportAddlCriteria1 = reportAddlCriteria1;
		}

		public String getReportRemarks() {
			return reportRemarks;
		}

		public void setReportRemarks(String reportRemarks) {
			this.reportRemarks = reportRemarks;
		}

		public String getModificationRemarks() {
			return modificationRemarks;
		}

		public void setModificationRemarks(String modificationRemarks) {
			this.modificationRemarks = modificationRemarks;
		}

		public String getDataEntryVersion() {
			return dataEntryVersion;
		}

		public void setDataEntryVersion(String dataEntryVersion) {
			this.dataEntryVersion = dataEntryVersion;
		}

		public BigDecimal getAcctBalanceInpula() {
			return acctBalanceInpula;
		}

		public void setAcctBalanceInpula(BigDecimal acctBalanceInpula) {
			this.acctBalanceInpula = acctBalanceInpula;
		}

		public Date getReportDate() {
			return reportDate;
		}

		public void setReportDate(Date reportDate) {
			this.reportDate = reportDate;
		}

		public String getReportName() {
			return reportName;
		}

		public void setReportName(String reportName) {
			this.reportName = reportName;
		}

		public String getCreateUser() {
			return createUser;
		}

		public void setCreateUser(String createUser) {
			this.createUser = createUser;
		}

		public Date getCreateTime() {
			return createTime;
		}

		public void setCreateTime(Date createTime) {
			this.createTime = createTime;
		}

		public String getModifyUser() {
			return modifyUser;
		}

		public void setModifyUser(String modifyUser) {
			this.modifyUser = modifyUser;
		}

		public Date getModifyTime() {
			return modifyTime;
		}

		public void setModifyTime(Date modifyTime) {
			this.modifyTime = modifyTime;
		}

		public String getVerifyUser() {
			return verifyUser;
		}

		public void setVerifyUser(String verifyUser) {
			this.verifyUser = verifyUser;
		}

		public Date getVerifyTime() {
			return verifyTime;
		}

		public void setVerifyTime(Date verifyTime) {
			this.verifyTime = verifyTime;
		}

		public String getEntityFlg() {
			return entityFlg;
		}

		public void setEntityFlg(String entityFlg) {
			this.entityFlg = entityFlg;
		}

		public String getModifyFlg() {
			return modifyFlg;
		}

		public void setModifyFlg(String modifyFlg) {
			this.modifyFlg = modifyFlg;
		}

		public String getDelFlg() {
			return delFlg;
		}

		public void setDelFlg(String delFlg) {
			this.delFlg = delFlg;
		}

		public String getCcy() {
			return ccy;
		}

		public void setCcy(String ccy) {
			this.ccy = ccy;
		}

		public String getSegment() {
			return segment;
		}

		public void setSegment(String segment) {
			this.segment = segment;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public String getMatBuck1() {
			return matBuck1;
		}

		public void setMatBuck1(String matBuck1) {
			this.matBuck1 = matBuck1;
		}

		public BigDecimal getExRateBuy() {
			return exRateBuy;
		}

		public void setExRateBuy(BigDecimal exRateBuy) {
			this.exRateBuy = exRateBuy;
		}

		public BigDecimal getExRateSell() {
			return exRateSell;
		}

		public void setExRateSell(BigDecimal exRateSell) {
			this.exRateSell = exRateSell;
		}

		public BigDecimal getNotice0to31() {
			return notice0to31;
		}

		public void setNotice0to31(BigDecimal notice0to31) {
			this.notice0to31 = notice0to31;
		}

		public BigDecimal getNotice32to88() {
			return notice32to88;
		}

		public void setNotice32to88(BigDecimal notice32to88) {
			this.notice32to88 = notice32to88;
		}

		public BigDecimal getCerOfDepo() {
			return cerOfDepo;
		}

		public void setCerOfDepo(BigDecimal cerOfDepo) {
			this.cerOfDepo = cerOfDepo;
		}

		public BigDecimal getImportValue() {
			return importValue;
		}

		public void setImportValue(BigDecimal importValue) {
			this.importValue = importValue;
		}

		public BigDecimal getInvestment() {
			return investment;
		}

		public void setInvestment(BigDecimal investment) {
			this.investment = investment;
		}

		public BigDecimal getOther() {
			return other;
		}

		public void setOther(BigDecimal other) {
			this.other = other;
		}

		public BigDecimal getResidents() {
			return residents;
		}

		public void setResidents(BigDecimal residents) {
			this.residents = residents;
		}

		public BigDecimal getNonResidents() {
			return nonResidents;
		}

		public void setNonResidents(BigDecimal nonResidents) {
			this.nonResidents = nonResidents;
		}

		public Long getSno() {
			return sno;
		}

		public void setSno(Long sno) {
			this.sno = sno;
		}

		public String getReportCode() {
			return reportCode;
		}

		public void setReportCode(String reportCode) {
			this.reportCode = reportCode;
		}

	}

	// ------------------------------
	// ENTITY: BRRS_M_DEP3_MANUAL_SUMMARY
	// ------------------------------
	public static class M_DEP3_Manual_Summary_Entity {

		@Id
		@Temporal(TemporalType.DATE)
		@DateTimeFormat(pattern = "dd/MM/yyyy")
		private Date report_date;
		private BigDecimal report_version;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		private BigDecimal r11_ex_rate_buy;
		private BigDecimal r11_ex_rate_mid;
		private BigDecimal r11_ex_rate_sell;

		private BigDecimal r11_notice_0to31;
		private BigDecimal r11_notice_32to88;

		private BigDecimal r11_cer_of_depo;

		private BigDecimal r12_ex_rate_buy;
		private BigDecimal r12_ex_rate_mid;
		private BigDecimal r12_ex_rate_sell;

		private BigDecimal r12_notice_0to31;
		private BigDecimal r12_notice_32to88;

		private BigDecimal r12_cer_of_depo;

		private BigDecimal r13_ex_rate_buy;
		private BigDecimal r13_ex_rate_mid;
		private BigDecimal r13_ex_rate_sell;

		private BigDecimal r13_notice_0to31;
		private BigDecimal r13_notice_32to88;

		private BigDecimal r13_cer_of_depo;

		private BigDecimal r14_ex_rate_buy;
		private BigDecimal r14_ex_rate_mid;
		private BigDecimal r14_ex_rate_sell;

		private BigDecimal r14_notice_0to31;
		private BigDecimal r14_notice_32to88;

		private BigDecimal r14_cer_of_depo;

		private BigDecimal r15_ex_rate_buy;
		private BigDecimal r15_ex_rate_mid;
		private BigDecimal r15_ex_rate_sell;

		private BigDecimal r15_notice_0to31;
		private BigDecimal r15_notice_32to88;

		private BigDecimal r15_cer_of_depo;

		private BigDecimal r16_ex_rate_buy;
		private BigDecimal r16_ex_rate_mid;
		private BigDecimal r16_ex_rate_sell;

		private BigDecimal r16_notice_0to31;
		private BigDecimal r16_notice_32to88;

		private BigDecimal r16_cer_of_depo;

		private BigDecimal r18_notice_0to31;
		private BigDecimal r18_notice_32to88;

		private BigDecimal r18_cer_of_depo;

		private BigDecimal r28_import;
		private BigDecimal r28_investment;
		private BigDecimal r28_other;

		private BigDecimal r29_import;
		private BigDecimal r29_investment;
		private BigDecimal r29_other;

		private BigDecimal r30_import;
		private BigDecimal r30_investment;
		private BigDecimal r30_other;

		private BigDecimal r31_import;
		private BigDecimal r31_investment;
		private BigDecimal r31_other;

		private BigDecimal r32_import;
		private BigDecimal r32_investment;
		private BigDecimal r32_other;

		private BigDecimal r33_import;
		private BigDecimal r33_investment;
		private BigDecimal r33_other;

		private BigDecimal r34_import;
		private BigDecimal r34_investment;
		private BigDecimal r34_other;

		private BigDecimal r28_residents;
		private BigDecimal r28_non_residents;

		private BigDecimal r29_residents;
		private BigDecimal r29_non_residents;

		private BigDecimal r30_residents;
		private BigDecimal r30_non_residents;

		private BigDecimal r31_residents;
		private BigDecimal r31_non_residents;

		private BigDecimal r32_residents;
		private BigDecimal r32_non_residents;

		private BigDecimal r33_residents;
		private BigDecimal r33_non_residents;

		private BigDecimal r34_residents;
		private BigDecimal r34_non_residents;

		public Date getReport_date() {
			return report_date;
		}

		public void setReport_date(Date report_date) {
			this.report_date = report_date;
		}

		public BigDecimal getReport_version() {
			return report_version;
		}

		public void setReport_version(BigDecimal report_version) {
			this.report_version = report_version;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}

		public BigDecimal getR11_ex_rate_buy() {
			return r11_ex_rate_buy;
		}

		public void setR11_ex_rate_buy(BigDecimal r11_ex_rate_buy) {
			this.r11_ex_rate_buy = r11_ex_rate_buy;
		}

		public BigDecimal getR11_ex_rate_sell() {
			return r11_ex_rate_sell;
		}

		public void setR11_ex_rate_sell(BigDecimal r11_ex_rate_sell) {
			this.r11_ex_rate_sell = r11_ex_rate_sell;
		}

		public BigDecimal getR11_notice_0to31() {
			return r11_notice_0to31;
		}

		public void setR11_notice_0to31(BigDecimal r11_notice_0to31) {
			this.r11_notice_0to31 = r11_notice_0to31;
		}

		public BigDecimal getR11_notice_32to88() {
			return r11_notice_32to88;
		}

		public void setR11_notice_32to88(BigDecimal r11_notice_32to88) {
			this.r11_notice_32to88 = r11_notice_32to88;
		}

		public BigDecimal getR11_cer_of_depo() {
			return r11_cer_of_depo;
		}

		public void setR11_cer_of_depo(BigDecimal r11_cer_of_depo) {
			this.r11_cer_of_depo = r11_cer_of_depo;
		}

		public BigDecimal getR12_ex_rate_buy() {
			return r12_ex_rate_buy;
		}

		public void setR12_ex_rate_buy(BigDecimal r12_ex_rate_buy) {
			this.r12_ex_rate_buy = r12_ex_rate_buy;
		}

		public BigDecimal getR12_ex_rate_sell() {
			return r12_ex_rate_sell;
		}

		public void setR12_ex_rate_sell(BigDecimal r12_ex_rate_sell) {
			this.r12_ex_rate_sell = r12_ex_rate_sell;
		}

		public BigDecimal getR12_notice_0to31() {
			return r12_notice_0to31;
		}

		public void setR12_notice_0to31(BigDecimal r12_notice_0to31) {
			this.r12_notice_0to31 = r12_notice_0to31;
		}

		public BigDecimal getR12_notice_32to88() {
			return r12_notice_32to88;
		}

		public void setR12_notice_32to88(BigDecimal r12_notice_32to88) {
			this.r12_notice_32to88 = r12_notice_32to88;
		}

		public BigDecimal getR12_cer_of_depo() {
			return r12_cer_of_depo;
		}

		public void setR12_cer_of_depo(BigDecimal r12_cer_of_depo) {
			this.r12_cer_of_depo = r12_cer_of_depo;
		}

		public BigDecimal getR13_ex_rate_buy() {
			return r13_ex_rate_buy;
		}

		public void setR13_ex_rate_buy(BigDecimal r13_ex_rate_buy) {
			this.r13_ex_rate_buy = r13_ex_rate_buy;
		}

		public BigDecimal getR13_ex_rate_sell() {
			return r13_ex_rate_sell;
		}

		public void setR13_ex_rate_sell(BigDecimal r13_ex_rate_sell) {
			this.r13_ex_rate_sell = r13_ex_rate_sell;
		}

		public BigDecimal getR13_notice_0to31() {
			return r13_notice_0to31;
		}

		public void setR13_notice_0to31(BigDecimal r13_notice_0to31) {
			this.r13_notice_0to31 = r13_notice_0to31;
		}

		public BigDecimal getR13_notice_32to88() {
			return r13_notice_32to88;
		}

		public void setR13_notice_32to88(BigDecimal r13_notice_32to88) {
			this.r13_notice_32to88 = r13_notice_32to88;
		}

		public BigDecimal getR13_cer_of_depo() {
			return r13_cer_of_depo;
		}

		public void setR13_cer_of_depo(BigDecimal r13_cer_of_depo) {
			this.r13_cer_of_depo = r13_cer_of_depo;
		}

		public BigDecimal getR14_ex_rate_buy() {
			return r14_ex_rate_buy;
		}

		public void setR14_ex_rate_buy(BigDecimal r14_ex_rate_buy) {
			this.r14_ex_rate_buy = r14_ex_rate_buy;
		}

		public BigDecimal getR14_ex_rate_sell() {
			return r14_ex_rate_sell;
		}

		public void setR14_ex_rate_sell(BigDecimal r14_ex_rate_sell) {
			this.r14_ex_rate_sell = r14_ex_rate_sell;
		}

		public BigDecimal getR14_notice_0to31() {
			return r14_notice_0to31;
		}

		public void setR14_notice_0to31(BigDecimal r14_notice_0to31) {
			this.r14_notice_0to31 = r14_notice_0to31;
		}

		public BigDecimal getR14_notice_32to88() {
			return r14_notice_32to88;
		}

		public void setR14_notice_32to88(BigDecimal r14_notice_32to88) {
			this.r14_notice_32to88 = r14_notice_32to88;
		}

		public BigDecimal getR14_cer_of_depo() {
			return r14_cer_of_depo;
		}

		public void setR14_cer_of_depo(BigDecimal r14_cer_of_depo) {
			this.r14_cer_of_depo = r14_cer_of_depo;
		}

		public BigDecimal getR15_ex_rate_buy() {
			return r15_ex_rate_buy;
		}

		public void setR15_ex_rate_buy(BigDecimal r15_ex_rate_buy) {
			this.r15_ex_rate_buy = r15_ex_rate_buy;
		}

		public BigDecimal getR15_ex_rate_sell() {
			return r15_ex_rate_sell;
		}

		public void setR15_ex_rate_sell(BigDecimal r15_ex_rate_sell) {
			this.r15_ex_rate_sell = r15_ex_rate_sell;
		}

		public BigDecimal getR15_notice_0to31() {
			return r15_notice_0to31;
		}

		public void setR15_notice_0to31(BigDecimal r15_notice_0to31) {
			this.r15_notice_0to31 = r15_notice_0to31;
		}

		public BigDecimal getR15_notice_32to88() {
			return r15_notice_32to88;
		}

		public void setR15_notice_32to88(BigDecimal r15_notice_32to88) {
			this.r15_notice_32to88 = r15_notice_32to88;
		}

		public BigDecimal getR15_cer_of_depo() {
			return r15_cer_of_depo;
		}

		public void setR15_cer_of_depo(BigDecimal r15_cer_of_depo) {
			this.r15_cer_of_depo = r15_cer_of_depo;
		}

		public BigDecimal getR16_ex_rate_buy() {
			return r16_ex_rate_buy;
		}

		public void setR16_ex_rate_buy(BigDecimal r16_ex_rate_buy) {
			this.r16_ex_rate_buy = r16_ex_rate_buy;
		}

		public BigDecimal getR16_ex_rate_sell() {
			return r16_ex_rate_sell;
		}

		public void setR16_ex_rate_sell(BigDecimal r16_ex_rate_sell) {
			this.r16_ex_rate_sell = r16_ex_rate_sell;
		}

		public BigDecimal getR16_notice_0to31() {
			return r16_notice_0to31;
		}

		public void setR16_notice_0to31(BigDecimal r16_notice_0to31) {
			this.r16_notice_0to31 = r16_notice_0to31;
		}

		public BigDecimal getR16_notice_32to88() {
			return r16_notice_32to88;
		}

		public void setR16_notice_32to88(BigDecimal r16_notice_32to88) {
			this.r16_notice_32to88 = r16_notice_32to88;
		}

		public BigDecimal getR16_cer_of_depo() {
			return r16_cer_of_depo;
		}

		public void setR16_cer_of_depo(BigDecimal r16_cer_of_depo) {
			this.r16_cer_of_depo = r16_cer_of_depo;
		}

		public BigDecimal getR18_notice_0to31() {
			return r18_notice_0to31;
		}

		public void setR18_notice_0to31(BigDecimal r18_notice_0to31) {
			this.r18_notice_0to31 = r18_notice_0to31;
		}

		public BigDecimal getR18_notice_32to88() {
			return r18_notice_32to88;
		}

		public void setR18_notice_32to88(BigDecimal r18_notice_32to88) {
			this.r18_notice_32to88 = r18_notice_32to88;
		}

		public BigDecimal getR18_cer_of_depo() {
			return r18_cer_of_depo;
		}

		public void setR18_cer_of_depo(BigDecimal r18_cer_of_depo) {
			this.r18_cer_of_depo = r18_cer_of_depo;
		}

		public BigDecimal getR28_import() {
			return r28_import;
		}

		public void setR28_import(BigDecimal r28_import) {
			this.r28_import = r28_import;
		}

		public BigDecimal getR28_investment() {
			return r28_investment;
		}

		public void setR28_investment(BigDecimal r28_investment) {
			this.r28_investment = r28_investment;
		}

		public BigDecimal getR28_other() {
			return r28_other;
		}

		public void setR28_other(BigDecimal r28_other) {
			this.r28_other = r28_other;
		}

		public BigDecimal getR29_import() {
			return r29_import;
		}

		public void setR29_import(BigDecimal r29_import) {
			this.r29_import = r29_import;
		}

		public BigDecimal getR29_investment() {
			return r29_investment;
		}

		public void setR29_investment(BigDecimal r29_investment) {
			this.r29_investment = r29_investment;
		}

		public BigDecimal getR29_other() {
			return r29_other;
		}

		public void setR29_other(BigDecimal r29_other) {
			this.r29_other = r29_other;
		}

		public BigDecimal getR30_import() {
			return r30_import;
		}

		public void setR30_import(BigDecimal r30_import) {
			this.r30_import = r30_import;
		}

		public BigDecimal getR30_investment() {
			return r30_investment;
		}

		public void setR30_investment(BigDecimal r30_investment) {
			this.r30_investment = r30_investment;
		}

		public BigDecimal getR30_other() {
			return r30_other;
		}

		public void setR30_other(BigDecimal r30_other) {
			this.r30_other = r30_other;
		}

		public BigDecimal getR31_import() {
			return r31_import;
		}

		public void setR31_import(BigDecimal r31_import) {
			this.r31_import = r31_import;
		}

		public BigDecimal getR31_investment() {
			return r31_investment;
		}

		public void setR31_investment(BigDecimal r31_investment) {
			this.r31_investment = r31_investment;
		}

		public BigDecimal getR31_other() {
			return r31_other;
		}

		public void setR31_other(BigDecimal r31_other) {
			this.r31_other = r31_other;
		}

		public BigDecimal getR32_import() {
			return r32_import;
		}

		public void setR32_import(BigDecimal r32_import) {
			this.r32_import = r32_import;
		}

		public BigDecimal getR32_investment() {
			return r32_investment;
		}

		public void setR32_investment(BigDecimal r32_investment) {
			this.r32_investment = r32_investment;
		}

		public BigDecimal getR32_other() {
			return r32_other;
		}

		public void setR32_other(BigDecimal r32_other) {
			this.r32_other = r32_other;
		}

		public BigDecimal getR33_import() {
			return r33_import;
		}

		public void setR33_import(BigDecimal r33_import) {
			this.r33_import = r33_import;
		}

		public BigDecimal getR33_investment() {
			return r33_investment;
		}

		public void setR33_investment(BigDecimal r33_investment) {
			this.r33_investment = r33_investment;
		}

		public BigDecimal getR33_other() {
			return r33_other;
		}

		public void setR33_other(BigDecimal r33_other) {
			this.r33_other = r33_other;
		}

		public BigDecimal getR34_import() {
			return r34_import;
		}

		public void setR34_import(BigDecimal r34_import) {
			this.r34_import = r34_import;
		}

		public BigDecimal getR34_investment() {
			return r34_investment;
		}

		public void setR34_investment(BigDecimal r34_investment) {
			this.r34_investment = r34_investment;
		}

		public BigDecimal getR34_other() {
			return r34_other;
		}

		public void setR34_other(BigDecimal r34_other) {
			this.r34_other = r34_other;
		}

		public BigDecimal getR28_residents() {
			return r28_residents;
		}

		public void setR28_residents(BigDecimal r28_residents) {
			this.r28_residents = r28_residents;
		}

		public BigDecimal getR28_non_residents() {
			return r28_non_residents;
		}

		public void setR28_non_residents(BigDecimal r28_non_residents) {
			this.r28_non_residents = r28_non_residents;
		}

		public BigDecimal getR29_residents() {
			return r29_residents;
		}

		public void setR29_residents(BigDecimal r29_residents) {
			this.r29_residents = r29_residents;
		}

		public BigDecimal getR29_non_residents() {
			return r29_non_residents;
		}

		public void setR29_non_residents(BigDecimal r29_non_residents) {
			this.r29_non_residents = r29_non_residents;
		}

		public BigDecimal getR30_residents() {
			return r30_residents;
		}

		public void setR30_residents(BigDecimal r30_residents) {
			this.r30_residents = r30_residents;
		}

		public BigDecimal getR30_non_residents() {
			return r30_non_residents;
		}

		public void setR30_non_residents(BigDecimal r30_non_residents) {
			this.r30_non_residents = r30_non_residents;
		}

		public BigDecimal getR31_residents() {
			return r31_residents;
		}

		public void setR31_residents(BigDecimal r31_residents) {
			this.r31_residents = r31_residents;
		}

		public BigDecimal getR31_non_residents() {
			return r31_non_residents;
		}

		public void setR31_non_residents(BigDecimal r31_non_residents) {
			this.r31_non_residents = r31_non_residents;
		}

		public BigDecimal getR32_residents() {
			return r32_residents;
		}

		public void setR32_residents(BigDecimal r32_residents) {
			this.r32_residents = r32_residents;
		}

		public BigDecimal getR32_non_residents() {
			return r32_non_residents;
		}

		public void setR32_non_residents(BigDecimal r32_non_residents) {
			this.r32_non_residents = r32_non_residents;
		}

		public BigDecimal getR33_residents() {
			return r33_residents;
		}

		public void setR33_residents(BigDecimal r33_residents) {
			this.r33_residents = r33_residents;
		}

		public BigDecimal getR33_non_residents() {
			return r33_non_residents;
		}

		public void setR33_non_residents(BigDecimal r33_non_residents) {
			this.r33_non_residents = r33_non_residents;
		}

		public BigDecimal getR34_residents() {
			return r34_residents;
		}

		public void setR34_residents(BigDecimal r34_residents) {
			this.r34_residents = r34_residents;
		}

		public BigDecimal getR34_non_residents() {
			return r34_non_residents;
		}

		public void setR34_non_residents(BigDecimal r34_non_residents) {
			this.r34_non_residents = r34_non_residents;
		}

		public BigDecimal getR11_ex_rate_mid() {
			return r11_ex_rate_mid;
		}

		public void setR11_ex_rate_mid(BigDecimal r11_ex_rate_mid) {
			this.r11_ex_rate_mid = r11_ex_rate_mid;
		}

		public BigDecimal getR12_ex_rate_mid() {
			return r12_ex_rate_mid;
		}

		public void setR12_ex_rate_mid(BigDecimal r12_ex_rate_mid) {
			this.r12_ex_rate_mid = r12_ex_rate_mid;
		}

		public BigDecimal getR13_ex_rate_mid() {
			return r13_ex_rate_mid;
		}

		public void setR13_ex_rate_mid(BigDecimal r13_ex_rate_mid) {
			this.r13_ex_rate_mid = r13_ex_rate_mid;
		}

		public BigDecimal getR14_ex_rate_mid() {
			return r14_ex_rate_mid;
		}

		public void setR14_ex_rate_mid(BigDecimal r14_ex_rate_mid) {
			this.r14_ex_rate_mid = r14_ex_rate_mid;
		}

		public BigDecimal getR15_ex_rate_mid() {
			return r15_ex_rate_mid;
		}

		public void setR15_ex_rate_mid(BigDecimal r15_ex_rate_mid) {
			this.r15_ex_rate_mid = r15_ex_rate_mid;
		}

		public BigDecimal getR16_ex_rate_mid() {
			return r16_ex_rate_mid;
		}

		public void setR16_ex_rate_mid(BigDecimal r16_ex_rate_mid) {
			this.r16_ex_rate_mid = r16_ex_rate_mid;
		}

		public M_DEP3_Manual_Summary_Entity() {
			super();
			// TODO Auto-generated constructor stub
		}

	}

	// ------------------------------
	// ENTITY: BRRS_M_DEP3_MANUAL_ARCHIVAL_SUMMARY
	// ------------------------------
	public static class M_DEP3_Manual_Archival_Summary_Entity {

		@Id
		@Temporal(TemporalType.DATE)
		@DateTimeFormat(pattern = "dd/MM/yyyy")
		private Date report_date;
		private BigDecimal report_version;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		private BigDecimal r11_ex_rate_buy;
		private BigDecimal r11_ex_rate_mid;
		private BigDecimal r11_ex_rate_sell;

		private BigDecimal r11_notice_0to31;
		private BigDecimal r11_notice_32to88;

		private BigDecimal r11_cer_of_depo;

		private BigDecimal r12_ex_rate_buy;
		private BigDecimal r12_ex_rate_mid;
		private BigDecimal r12_ex_rate_sell;

		private BigDecimal r12_notice_0to31;
		private BigDecimal r12_notice_32to88;

		private BigDecimal r12_cer_of_depo;

		private BigDecimal r13_ex_rate_buy;
		private BigDecimal r13_ex_rate_mid;
		private BigDecimal r13_ex_rate_sell;

		private BigDecimal r13_notice_0to31;
		private BigDecimal r13_notice_32to88;

		private BigDecimal r13_cer_of_depo;

		private BigDecimal r14_ex_rate_buy;
		private BigDecimal r14_ex_rate_mid;
		private BigDecimal r14_ex_rate_sell;

		private BigDecimal r14_notice_0to31;
		private BigDecimal r14_notice_32to88;

		private BigDecimal r14_cer_of_depo;

		private BigDecimal r15_ex_rate_buy;
		private BigDecimal r15_ex_rate_mid;
		private BigDecimal r15_ex_rate_sell;

		private BigDecimal r15_notice_0to31;
		private BigDecimal r15_notice_32to88;

		private BigDecimal r15_cer_of_depo;

		private BigDecimal r16_ex_rate_buy;
		private BigDecimal r16_ex_rate_mid;
		private BigDecimal r16_ex_rate_sell;

		private BigDecimal r16_notice_0to31;
		private BigDecimal r16_notice_32to88;

		private BigDecimal r16_cer_of_depo;

		private BigDecimal r18_notice_0to31;
		private BigDecimal r18_notice_32to88;

		private BigDecimal r18_cer_of_depo;

		private BigDecimal r28_import;
		private BigDecimal r28_investment;
		private BigDecimal r28_other;

		private BigDecimal r29_import;
		private BigDecimal r29_investment;
		private BigDecimal r29_other;

		private BigDecimal r30_import;
		private BigDecimal r30_investment;
		private BigDecimal r30_other;

		private BigDecimal r31_import;
		private BigDecimal r31_investment;
		private BigDecimal r31_other;

		private BigDecimal r32_import;
		private BigDecimal r32_investment;
		private BigDecimal r32_other;

		private BigDecimal r33_import;
		private BigDecimal r33_investment;
		private BigDecimal r33_other;

		private BigDecimal r34_import;
		private BigDecimal r34_investment;
		private BigDecimal r34_other;

		private BigDecimal r28_residents;
		private BigDecimal r28_non_residents;

		private BigDecimal r29_residents;
		private BigDecimal r29_non_residents;

		private BigDecimal r30_residents;
		private BigDecimal r30_non_residents;

		private BigDecimal r31_residents;
		private BigDecimal r31_non_residents;

		private BigDecimal r32_residents;
		private BigDecimal r32_non_residents;

		private BigDecimal r33_residents;
		private BigDecimal r33_non_residents;

		private BigDecimal r34_residents;
		private BigDecimal r34_non_residents;

		public Date getReport_date() {
			return report_date;
		}

		public void setReport_date(Date report_date) {
			this.report_date = report_date;
		}

		public BigDecimal getReport_version() {
			return report_version;
		}

		public void setReport_version(BigDecimal report_version) {
			this.report_version = report_version;
		}

		public String getReport_frequency() {
			return report_frequency;
		}

		public void setReport_frequency(String report_frequency) {
			this.report_frequency = report_frequency;
		}

		public String getReport_code() {
			return report_code;
		}

		public void setReport_code(String report_code) {
			this.report_code = report_code;
		}

		public String getReport_desc() {
			return report_desc;
		}

		public void setReport_desc(String report_desc) {
			this.report_desc = report_desc;
		}

		public String getEntity_flg() {
			return entity_flg;
		}

		public void setEntity_flg(String entity_flg) {
			this.entity_flg = entity_flg;
		}

		public String getModify_flg() {
			return modify_flg;
		}

		public void setModify_flg(String modify_flg) {
			this.modify_flg = modify_flg;
		}

		public String getDel_flg() {
			return del_flg;
		}

		public void setDel_flg(String del_flg) {
			this.del_flg = del_flg;
		}

		public BigDecimal getR11_ex_rate_buy() {
			return r11_ex_rate_buy;
		}

		public void setR11_ex_rate_buy(BigDecimal r11_ex_rate_buy) {
			this.r11_ex_rate_buy = r11_ex_rate_buy;
		}

		public BigDecimal getR11_ex_rate_sell() {
			return r11_ex_rate_sell;
		}

		public void setR11_ex_rate_sell(BigDecimal r11_ex_rate_sell) {
			this.r11_ex_rate_sell = r11_ex_rate_sell;
		}

		public BigDecimal getR11_notice_0to31() {
			return r11_notice_0to31;
		}

		public void setR11_notice_0to31(BigDecimal r11_notice_0to31) {
			this.r11_notice_0to31 = r11_notice_0to31;
		}

		public BigDecimal getR11_notice_32to88() {
			return r11_notice_32to88;
		}

		public void setR11_notice_32to88(BigDecimal r11_notice_32to88) {
			this.r11_notice_32to88 = r11_notice_32to88;
		}

		public BigDecimal getR11_cer_of_depo() {
			return r11_cer_of_depo;
		}

		public void setR11_cer_of_depo(BigDecimal r11_cer_of_depo) {
			this.r11_cer_of_depo = r11_cer_of_depo;
		}

		public BigDecimal getR12_ex_rate_buy() {
			return r12_ex_rate_buy;
		}

		public void setR12_ex_rate_buy(BigDecimal r12_ex_rate_buy) {
			this.r12_ex_rate_buy = r12_ex_rate_buy;
		}

		public BigDecimal getR12_ex_rate_sell() {
			return r12_ex_rate_sell;
		}

		public void setR12_ex_rate_sell(BigDecimal r12_ex_rate_sell) {
			this.r12_ex_rate_sell = r12_ex_rate_sell;
		}

		public BigDecimal getR12_notice_0to31() {
			return r12_notice_0to31;
		}

		public void setR12_notice_0to31(BigDecimal r12_notice_0to31) {
			this.r12_notice_0to31 = r12_notice_0to31;
		}

		public BigDecimal getR12_notice_32to88() {
			return r12_notice_32to88;
		}

		public void setR12_notice_32to88(BigDecimal r12_notice_32to88) {
			this.r12_notice_32to88 = r12_notice_32to88;
		}

		public BigDecimal getR12_cer_of_depo() {
			return r12_cer_of_depo;
		}

		public void setR12_cer_of_depo(BigDecimal r12_cer_of_depo) {
			this.r12_cer_of_depo = r12_cer_of_depo;
		}

		public BigDecimal getR13_ex_rate_buy() {
			return r13_ex_rate_buy;
		}

		public void setR13_ex_rate_buy(BigDecimal r13_ex_rate_buy) {
			this.r13_ex_rate_buy = r13_ex_rate_buy;
		}

		public BigDecimal getR13_ex_rate_sell() {
			return r13_ex_rate_sell;
		}

		public void setR13_ex_rate_sell(BigDecimal r13_ex_rate_sell) {
			this.r13_ex_rate_sell = r13_ex_rate_sell;
		}

		public BigDecimal getR13_notice_0to31() {
			return r13_notice_0to31;
		}

		public void setR13_notice_0to31(BigDecimal r13_notice_0to31) {
			this.r13_notice_0to31 = r13_notice_0to31;
		}

		public BigDecimal getR13_notice_32to88() {
			return r13_notice_32to88;
		}

		public void setR13_notice_32to88(BigDecimal r13_notice_32to88) {
			this.r13_notice_32to88 = r13_notice_32to88;
		}

		public BigDecimal getR13_cer_of_depo() {
			return r13_cer_of_depo;
		}

		public void setR13_cer_of_depo(BigDecimal r13_cer_of_depo) {
			this.r13_cer_of_depo = r13_cer_of_depo;
		}

		public BigDecimal getR14_ex_rate_buy() {
			return r14_ex_rate_buy;
		}

		public void setR14_ex_rate_buy(BigDecimal r14_ex_rate_buy) {
			this.r14_ex_rate_buy = r14_ex_rate_buy;
		}

		public BigDecimal getR14_ex_rate_sell() {
			return r14_ex_rate_sell;
		}

		public void setR14_ex_rate_sell(BigDecimal r14_ex_rate_sell) {
			this.r14_ex_rate_sell = r14_ex_rate_sell;
		}

		public BigDecimal getR14_notice_0to31() {
			return r14_notice_0to31;
		}

		public void setR14_notice_0to31(BigDecimal r14_notice_0to31) {
			this.r14_notice_0to31 = r14_notice_0to31;
		}

		public BigDecimal getR14_notice_32to88() {
			return r14_notice_32to88;
		}

		public void setR14_notice_32to88(BigDecimal r14_notice_32to88) {
			this.r14_notice_32to88 = r14_notice_32to88;
		}

		public BigDecimal getR14_cer_of_depo() {
			return r14_cer_of_depo;
		}

		public void setR14_cer_of_depo(BigDecimal r14_cer_of_depo) {
			this.r14_cer_of_depo = r14_cer_of_depo;
		}

		public BigDecimal getR15_ex_rate_buy() {
			return r15_ex_rate_buy;
		}

		public void setR15_ex_rate_buy(BigDecimal r15_ex_rate_buy) {
			this.r15_ex_rate_buy = r15_ex_rate_buy;
		}

		public BigDecimal getR15_ex_rate_sell() {
			return r15_ex_rate_sell;
		}

		public void setR15_ex_rate_sell(BigDecimal r15_ex_rate_sell) {
			this.r15_ex_rate_sell = r15_ex_rate_sell;
		}

		public BigDecimal getR15_notice_0to31() {
			return r15_notice_0to31;
		}

		public void setR15_notice_0to31(BigDecimal r15_notice_0to31) {
			this.r15_notice_0to31 = r15_notice_0to31;
		}

		public BigDecimal getR15_notice_32to88() {
			return r15_notice_32to88;
		}

		public void setR15_notice_32to88(BigDecimal r15_notice_32to88) {
			this.r15_notice_32to88 = r15_notice_32to88;
		}

		public BigDecimal getR15_cer_of_depo() {
			return r15_cer_of_depo;
		}

		public void setR15_cer_of_depo(BigDecimal r15_cer_of_depo) {
			this.r15_cer_of_depo = r15_cer_of_depo;
		}

		public BigDecimal getR16_ex_rate_buy() {
			return r16_ex_rate_buy;
		}

		public void setR16_ex_rate_buy(BigDecimal r16_ex_rate_buy) {
			this.r16_ex_rate_buy = r16_ex_rate_buy;
		}

		public BigDecimal getR16_ex_rate_sell() {
			return r16_ex_rate_sell;
		}

		public void setR16_ex_rate_sell(BigDecimal r16_ex_rate_sell) {
			this.r16_ex_rate_sell = r16_ex_rate_sell;
		}

		public BigDecimal getR16_notice_0to31() {
			return r16_notice_0to31;
		}

		public void setR16_notice_0to31(BigDecimal r16_notice_0to31) {
			this.r16_notice_0to31 = r16_notice_0to31;
		}

		public BigDecimal getR16_notice_32to88() {
			return r16_notice_32to88;
		}

		public void setR16_notice_32to88(BigDecimal r16_notice_32to88) {
			this.r16_notice_32to88 = r16_notice_32to88;
		}

		public BigDecimal getR16_cer_of_depo() {
			return r16_cer_of_depo;
		}

		public void setR16_cer_of_depo(BigDecimal r16_cer_of_depo) {
			this.r16_cer_of_depo = r16_cer_of_depo;
		}

		public BigDecimal getR18_notice_0to31() {
			return r18_notice_0to31;
		}

		public void setR18_notice_0to31(BigDecimal r18_notice_0to31) {
			this.r18_notice_0to31 = r18_notice_0to31;
		}

		public BigDecimal getR18_notice_32to88() {
			return r18_notice_32to88;
		}

		public void setR18_notice_32to88(BigDecimal r18_notice_32to88) {
			this.r18_notice_32to88 = r18_notice_32to88;
		}

		public BigDecimal getR18_cer_of_depo() {
			return r18_cer_of_depo;
		}

		public void setR18_cer_of_depo(BigDecimal r18_cer_of_depo) {
			this.r18_cer_of_depo = r18_cer_of_depo;
		}

		public BigDecimal getR28_import() {
			return r28_import;
		}

		public void setR28_import(BigDecimal r28_import) {
			this.r28_import = r28_import;
		}

		public BigDecimal getR28_investment() {
			return r28_investment;
		}

		public void setR28_investment(BigDecimal r28_investment) {
			this.r28_investment = r28_investment;
		}

		public BigDecimal getR28_other() {
			return r28_other;
		}

		public void setR28_other(BigDecimal r28_other) {
			this.r28_other = r28_other;
		}

		public BigDecimal getR29_import() {
			return r29_import;
		}

		public void setR29_import(BigDecimal r29_import) {
			this.r29_import = r29_import;
		}

		public BigDecimal getR29_investment() {
			return r29_investment;
		}

		public void setR29_investment(BigDecimal r29_investment) {
			this.r29_investment = r29_investment;
		}

		public BigDecimal getR29_other() {
			return r29_other;
		}

		public void setR29_other(BigDecimal r29_other) {
			this.r29_other = r29_other;
		}

		public BigDecimal getR30_import() {
			return r30_import;
		}

		public void setR30_import(BigDecimal r30_import) {
			this.r30_import = r30_import;
		}

		public BigDecimal getR30_investment() {
			return r30_investment;
		}

		public void setR30_investment(BigDecimal r30_investment) {
			this.r30_investment = r30_investment;
		}

		public BigDecimal getR30_other() {
			return r30_other;
		}

		public void setR30_other(BigDecimal r30_other) {
			this.r30_other = r30_other;
		}

		public BigDecimal getR31_import() {
			return r31_import;
		}

		public void setR31_import(BigDecimal r31_import) {
			this.r31_import = r31_import;
		}

		public BigDecimal getR31_investment() {
			return r31_investment;
		}

		public void setR31_investment(BigDecimal r31_investment) {
			this.r31_investment = r31_investment;
		}

		public BigDecimal getR31_other() {
			return r31_other;
		}

		public void setR31_other(BigDecimal r31_other) {
			this.r31_other = r31_other;
		}

		public BigDecimal getR32_import() {
			return r32_import;
		}

		public void setR32_import(BigDecimal r32_import) {
			this.r32_import = r32_import;
		}

		public BigDecimal getR32_investment() {
			return r32_investment;
		}

		public void setR32_investment(BigDecimal r32_investment) {
			this.r32_investment = r32_investment;
		}

		public BigDecimal getR32_other() {
			return r32_other;
		}

		public void setR32_other(BigDecimal r32_other) {
			this.r32_other = r32_other;
		}

		public BigDecimal getR33_import() {
			return r33_import;
		}

		public void setR33_import(BigDecimal r33_import) {
			this.r33_import = r33_import;
		}

		public BigDecimal getR33_investment() {
			return r33_investment;
		}

		public void setR33_investment(BigDecimal r33_investment) {
			this.r33_investment = r33_investment;
		}

		public BigDecimal getR33_other() {
			return r33_other;
		}

		public void setR33_other(BigDecimal r33_other) {
			this.r33_other = r33_other;
		}

		public BigDecimal getR34_import() {
			return r34_import;
		}

		public void setR34_import(BigDecimal r34_import) {
			this.r34_import = r34_import;
		}

		public BigDecimal getR34_investment() {
			return r34_investment;
		}

		public void setR34_investment(BigDecimal r34_investment) {
			this.r34_investment = r34_investment;
		}

		public BigDecimal getR34_other() {
			return r34_other;
		}

		public void setR34_other(BigDecimal r34_other) {
			this.r34_other = r34_other;
		}

		public BigDecimal getR28_residents() {
			return r28_residents;
		}

		public void setR28_residents(BigDecimal r28_residents) {
			this.r28_residents = r28_residents;
		}

		public BigDecimal getR28_non_residents() {
			return r28_non_residents;
		}

		public void setR28_non_residents(BigDecimal r28_non_residents) {
			this.r28_non_residents = r28_non_residents;
		}

		public BigDecimal getR29_residents() {
			return r29_residents;
		}

		public void setR29_residents(BigDecimal r29_residents) {
			this.r29_residents = r29_residents;
		}

		public BigDecimal getR29_non_residents() {
			return r29_non_residents;
		}

		public void setR29_non_residents(BigDecimal r29_non_residents) {
			this.r29_non_residents = r29_non_residents;
		}

		public BigDecimal getR30_residents() {
			return r30_residents;
		}

		public void setR30_residents(BigDecimal r30_residents) {
			this.r30_residents = r30_residents;
		}

		public BigDecimal getR30_non_residents() {
			return r30_non_residents;
		}

		public void setR30_non_residents(BigDecimal r30_non_residents) {
			this.r30_non_residents = r30_non_residents;
		}

		public BigDecimal getR31_residents() {
			return r31_residents;
		}

		public void setR31_residents(BigDecimal r31_residents) {
			this.r31_residents = r31_residents;
		}

		public BigDecimal getR31_non_residents() {
			return r31_non_residents;
		}

		public void setR31_non_residents(BigDecimal r31_non_residents) {
			this.r31_non_residents = r31_non_residents;
		}

		public BigDecimal getR32_residents() {
			return r32_residents;
		}

		public void setR32_residents(BigDecimal r32_residents) {
			this.r32_residents = r32_residents;
		}

		public BigDecimal getR32_non_residents() {
			return r32_non_residents;
		}

		public void setR32_non_residents(BigDecimal r32_non_residents) {
			this.r32_non_residents = r32_non_residents;
		}

		public BigDecimal getR33_residents() {
			return r33_residents;
		}

		public void setR33_residents(BigDecimal r33_residents) {
			this.r33_residents = r33_residents;
		}

		public BigDecimal getR33_non_residents() {
			return r33_non_residents;
		}

		public void setR33_non_residents(BigDecimal r33_non_residents) {
			this.r33_non_residents = r33_non_residents;
		}

		public BigDecimal getR34_residents() {
			return r34_residents;
		}

		public void setR34_residents(BigDecimal r34_residents) {
			this.r34_residents = r34_residents;
		}

		public BigDecimal getR34_non_residents() {
			return r34_non_residents;
		}

		public void setR34_non_residents(BigDecimal r34_non_residents) {
			this.r34_non_residents = r34_non_residents;
		}

		public BigDecimal getR11_ex_rate_mid() {
			return r11_ex_rate_mid;
		}

		public void setR11_ex_rate_mid(BigDecimal r11_ex_rate_mid) {
			this.r11_ex_rate_mid = r11_ex_rate_mid;
		}

		public BigDecimal getR12_ex_rate_mid() {
			return r12_ex_rate_mid;
		}

		public void setR12_ex_rate_mid(BigDecimal r12_ex_rate_mid) {
			this.r12_ex_rate_mid = r12_ex_rate_mid;
		}

		public BigDecimal getR13_ex_rate_mid() {
			return r13_ex_rate_mid;
		}

		public void setR13_ex_rate_mid(BigDecimal r13_ex_rate_mid) {
			this.r13_ex_rate_mid = r13_ex_rate_mid;
		}

		public BigDecimal getR14_ex_rate_mid() {
			return r14_ex_rate_mid;
		}

		public void setR14_ex_rate_mid(BigDecimal r14_ex_rate_mid) {
			this.r14_ex_rate_mid = r14_ex_rate_mid;
		}

		public BigDecimal getR15_ex_rate_mid() {
			return r15_ex_rate_mid;
		}

		public void setR15_ex_rate_mid(BigDecimal r15_ex_rate_mid) {
			this.r15_ex_rate_mid = r15_ex_rate_mid;
		}

		public BigDecimal getR16_ex_rate_mid() {
			return r16_ex_rate_mid;
		}

		public void setR16_ex_rate_mid(BigDecimal r16_ex_rate_mid) {
			this.r16_ex_rate_mid = r16_ex_rate_mid;
		}

		public M_DEP3_Manual_Archival_Summary_Entity() {
			super();
			// TODO Auto-generated constructor stub
		}

	}

	/* MAPPERS */

	// ------------------------------
	// ROW MAPPER FOR M_DEP3 SUMMARY ENTITY
	// ------------------------------
	public static class M_DEP3_Summary_EntityRowMapper implements RowMapper<M_DEP3_Summary_Entity> {
		@Override
		public M_DEP3_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_DEP3_Summary_Entity entity = new M_DEP3_Summary_Entity();
			entity.setR11_foreign_curr_acc_by_curr(rs.getString("r11_foreign_curr_acc_by_curr"));
			entity.setR11_ex_rate_buy(rs.getBigDecimal("r11_ex_rate_buy"));
			entity.setR11_ex_rate_mid(rs.getBigDecimal("r11_ex_rate_mid"));
			entity.setR11_ex_rate_sell(rs.getBigDecimal("r11_ex_rate_sell"));
			entity.setR11_current(rs.getBigDecimal("r11_current"));
			entity.setR11_call(rs.getBigDecimal("r11_call"));
			entity.setR11_savings(rs.getBigDecimal("r11_savings"));
			entity.setR11_notice_0to31(rs.getBigDecimal("r11_notice_0to31"));
			entity.setR11_notice_32to88(rs.getBigDecimal("r11_notice_32to88"));
			entity.setR11_fix_depo_91_day_depo(rs.getBigDecimal("r11_fix_depo_91_day_depo"));
			entity.setR11_fix_depo_1to2(rs.getBigDecimal("r11_fix_depo_1to2"));
			entity.setR11_fix_depo_4to6(rs.getBigDecimal("r11_fix_depo_4to6"));
			entity.setR11_fix_depo_7to12(rs.getBigDecimal("r11_fix_depo_7to12"));
			entity.setR11_fix_depo_13to18(rs.getBigDecimal("r11_fix_depo_13to18"));
			entity.setR11_fix_depo_19to24(rs.getBigDecimal("r11_fix_depo_19to24"));
			entity.setR11_fix_depo_over24(rs.getBigDecimal("r11_fix_depo_over24"));
			entity.setR11_cer_of_depo(rs.getBigDecimal("r11_cer_of_depo"));
			entity.setR11_total(rs.getBigDecimal("r11_total"));
			entity.setR11_pula_equivalent(rs.getBigDecimal("r11_pula_equivalent"));
			entity.setR11_avg_pula_equivalent(rs.getBigDecimal("r11_avg_pula_equivalent"));
			entity.setR12_foreign_curr_acc_by_curr(rs.getString("r12_foreign_curr_acc_by_curr"));
			entity.setR12_ex_rate_buy(rs.getBigDecimal("r12_ex_rate_buy"));
			entity.setR12_ex_rate_mid(rs.getBigDecimal("r12_ex_rate_mid"));
			entity.setR12_ex_rate_sell(rs.getBigDecimal("r12_ex_rate_sell"));
			entity.setR12_current(rs.getBigDecimal("r12_current"));
			entity.setR12_call(rs.getBigDecimal("r12_call"));
			entity.setR12_savings(rs.getBigDecimal("r12_savings"));
			entity.setR12_notice_0to31(rs.getBigDecimal("r12_notice_0to31"));
			entity.setR12_notice_32to88(rs.getBigDecimal("r12_notice_32to88"));
			entity.setR12_fix_depo_91_day_depo(rs.getBigDecimal("r12_fix_depo_91_day_depo"));
			entity.setR12_fix_depo_1to2(rs.getBigDecimal("r12_fix_depo_1to2"));
			entity.setR12_fix_depo_4to6(rs.getBigDecimal("r12_fix_depo_4to6"));
			entity.setR12_fix_depo_7to12(rs.getBigDecimal("r12_fix_depo_7to12"));
			entity.setR12_fix_depo_13to18(rs.getBigDecimal("r12_fix_depo_13to18"));
			entity.setR12_fix_depo_19to24(rs.getBigDecimal("r12_fix_depo_19to24"));
			entity.setR12_fix_depo_over24(rs.getBigDecimal("r12_fix_depo_over24"));
			entity.setR12_cer_of_depo(rs.getBigDecimal("r12_cer_of_depo"));
			entity.setR12_total(rs.getBigDecimal("r12_total"));
			entity.setR12_pula_equivalent(rs.getBigDecimal("r12_pula_equivalent"));
			entity.setR12_avg_pula_equivalent(rs.getBigDecimal("r12_avg_pula_equivalent"));
			entity.setR13_foreign_curr_acc_by_curr(rs.getString("r13_foreign_curr_acc_by_curr"));
			entity.setR13_ex_rate_buy(rs.getBigDecimal("r13_ex_rate_buy"));
			entity.setR13_ex_rate_mid(rs.getBigDecimal("r13_ex_rate_mid"));
			entity.setR13_ex_rate_sell(rs.getBigDecimal("r13_ex_rate_sell"));
			entity.setR13_current(rs.getBigDecimal("r13_current"));
			entity.setR13_call(rs.getBigDecimal("r13_call"));
			entity.setR13_savings(rs.getBigDecimal("r13_savings"));
			entity.setR13_notice_0to31(rs.getBigDecimal("r13_notice_0to31"));
			entity.setR13_notice_32to88(rs.getBigDecimal("r13_notice_32to88"));
			entity.setR13_fix_depo_91_day_depo(rs.getBigDecimal("r13_fix_depo_91_day_depo"));
			entity.setR13_fix_depo_1to2(rs.getBigDecimal("r13_fix_depo_1to2"));
			entity.setR13_fix_depo_4to6(rs.getBigDecimal("r13_fix_depo_4to6"));
			entity.setR13_fix_depo_7to12(rs.getBigDecimal("r13_fix_depo_7to12"));
			entity.setR13_fix_depo_13to18(rs.getBigDecimal("r13_fix_depo_13to18"));
			entity.setR13_fix_depo_19to24(rs.getBigDecimal("r13_fix_depo_19to24"));
			entity.setR13_fix_depo_over24(rs.getBigDecimal("r13_fix_depo_over24"));
			entity.setR13_cer_of_depo(rs.getBigDecimal("r13_cer_of_depo"));
			entity.setR13_total(rs.getBigDecimal("r13_total"));
			entity.setR13_pula_equivalent(rs.getBigDecimal("r13_pula_equivalent"));
			entity.setR13_avg_pula_equivalent(rs.getBigDecimal("r13_avg_pula_equivalent"));
			entity.setR14_foreign_curr_acc_by_curr(rs.getString("r14_foreign_curr_acc_by_curr"));
			entity.setR14_ex_rate_buy(rs.getBigDecimal("r14_ex_rate_buy"));
			entity.setR14_ex_rate_mid(rs.getBigDecimal("r14_ex_rate_mid"));
			entity.setR14_ex_rate_sell(rs.getBigDecimal("r14_ex_rate_sell"));
			entity.setR14_current(rs.getBigDecimal("r14_current"));
			entity.setR14_call(rs.getBigDecimal("r14_call"));
			entity.setR14_savings(rs.getBigDecimal("r14_savings"));
			entity.setR14_notice_0to31(rs.getBigDecimal("r14_notice_0to31"));
			entity.setR14_notice_32to88(rs.getBigDecimal("r14_notice_32to88"));
			entity.setR14_fix_depo_91_day_depo(rs.getBigDecimal("r14_fix_depo_91_day_depo"));
			entity.setR14_fix_depo_1to2(rs.getBigDecimal("r14_fix_depo_1to2"));
			entity.setR14_fix_depo_4to6(rs.getBigDecimal("r14_fix_depo_4to6"));
			entity.setR14_fix_depo_7to12(rs.getBigDecimal("r14_fix_depo_7to12"));
			entity.setR14_fix_depo_13to18(rs.getBigDecimal("r14_fix_depo_13to18"));
			entity.setR14_fix_depo_19to24(rs.getBigDecimal("r14_fix_depo_19to24"));
			entity.setR14_fix_depo_over24(rs.getBigDecimal("r14_fix_depo_over24"));
			entity.setR14_cer_of_depo(rs.getBigDecimal("r14_cer_of_depo"));
			entity.setR14_total(rs.getBigDecimal("r14_total"));
			entity.setR14_pula_equivalent(rs.getBigDecimal("r14_pula_equivalent"));
			entity.setR14_avg_pula_equivalent(rs.getBigDecimal("r14_avg_pula_equivalent"));
			entity.setR15_foreign_curr_acc_by_curr(rs.getString("r15_foreign_curr_acc_by_curr"));
			entity.setR15_ex_rate_buy(rs.getBigDecimal("r15_ex_rate_buy"));
			entity.setR15_ex_rate_mid(rs.getBigDecimal("r15_ex_rate_mid"));
			entity.setR15_ex_rate_sell(rs.getBigDecimal("r15_ex_rate_sell"));
			entity.setR15_current(rs.getBigDecimal("r15_current"));
			entity.setR15_call(rs.getBigDecimal("r15_call"));
			entity.setR15_savings(rs.getBigDecimal("r15_savings"));
			entity.setR15_notice_0to31(rs.getBigDecimal("r15_notice_0to31"));
			entity.setR15_notice_32to88(rs.getBigDecimal("r15_notice_32to88"));
			entity.setR15_fix_depo_91_day_depo(rs.getBigDecimal("r15_fix_depo_91_day_depo"));
			entity.setR15_fix_depo_1to2(rs.getBigDecimal("r15_fix_depo_1to2"));
			entity.setR15_fix_depo_4to6(rs.getBigDecimal("r15_fix_depo_4to6"));
			entity.setR15_fix_depo_7to12(rs.getBigDecimal("r15_fix_depo_7to12"));
			entity.setR15_fix_depo_13to18(rs.getBigDecimal("r15_fix_depo_13to18"));
			entity.setR15_fix_depo_19to24(rs.getBigDecimal("r15_fix_depo_19to24"));
			entity.setR15_fix_depo_over24(rs.getBigDecimal("r15_fix_depo_over24"));
			entity.setR15_cer_of_depo(rs.getBigDecimal("r15_cer_of_depo"));
			entity.setR15_total(rs.getBigDecimal("r15_total"));
			entity.setR15_pula_equivalent(rs.getBigDecimal("r15_pula_equivalent"));
			entity.setR15_avg_pula_equivalent(rs.getBigDecimal("r15_avg_pula_equivalent"));
			entity.setR16_foreign_curr_acc_by_curr(rs.getString("r16_foreign_curr_acc_by_curr"));
			entity.setR16_ex_rate_buy(rs.getBigDecimal("r16_ex_rate_buy"));
			entity.setR16_ex_rate_mid(rs.getBigDecimal("r16_ex_rate_mid"));
			entity.setR16_ex_rate_sell(rs.getBigDecimal("r16_ex_rate_sell"));
			entity.setR16_current(rs.getBigDecimal("r16_current"));
			entity.setR16_call(rs.getBigDecimal("r16_call"));
			entity.setR16_savings(rs.getBigDecimal("r16_savings"));
			entity.setR16_notice_0to31(rs.getBigDecimal("r16_notice_0to31"));
			entity.setR16_notice_32to88(rs.getBigDecimal("r16_notice_32to88"));
			entity.setR16_fix_depo_91_day_depo(rs.getBigDecimal("r16_fix_depo_91_day_depo"));
			entity.setR16_fix_depo_1to2(rs.getBigDecimal("r16_fix_depo_1to2"));
			entity.setR16_fix_depo_4to6(rs.getBigDecimal("r16_fix_depo_4to6"));
			entity.setR16_fix_depo_7to12(rs.getBigDecimal("r16_fix_depo_7to12"));
			entity.setR16_fix_depo_13to18(rs.getBigDecimal("r16_fix_depo_13to18"));
			entity.setR16_fix_depo_19to24(rs.getBigDecimal("r16_fix_depo_19to24"));
			entity.setR16_fix_depo_over24(rs.getBigDecimal("r16_fix_depo_over24"));
			entity.setR16_cer_of_depo(rs.getBigDecimal("r16_cer_of_depo"));
			entity.setR16_total(rs.getBigDecimal("r16_total"));
			entity.setR16_pula_equivalent(rs.getBigDecimal("r16_pula_equivalent"));
			entity.setR16_avg_pula_equivalent(rs.getBigDecimal("r16_avg_pula_equivalent"));
			entity.setR17_foreign_curr_acc_by_curr(rs.getString("r17_foreign_curr_acc_by_curr"));
			entity.setR17_ex_rate_buy(rs.getBigDecimal("r17_ex_rate_buy"));
			entity.setR17_ex_rate_mid(rs.getBigDecimal("r17_ex_rate_mid"));
			entity.setR17_ex_rate_sell(rs.getBigDecimal("r17_ex_rate_sell"));
			entity.setR17_current(rs.getBigDecimal("r17_current"));
			entity.setR17_call(rs.getBigDecimal("r17_call"));
			entity.setR17_savings(rs.getBigDecimal("r17_savings"));
			entity.setR17_notice_0to31(rs.getBigDecimal("r17_notice_0to31"));
			entity.setR17_notice_32to88(rs.getBigDecimal("r17_notice_32to88"));
			entity.setR17_fix_depo_91_day_depo(rs.getBigDecimal("r17_fix_depo_91_day_depo"));
			entity.setR17_fix_depo_1to2(rs.getBigDecimal("r17_fix_depo_1to2"));
			entity.setR17_fix_depo_4to6(rs.getBigDecimal("r17_fix_depo_4to6"));
			entity.setR17_fix_depo_7to12(rs.getBigDecimal("r17_fix_depo_7to12"));
			entity.setR17_fix_depo_13to18(rs.getBigDecimal("r17_fix_depo_13to18"));
			entity.setR17_fix_depo_19to24(rs.getBigDecimal("r17_fix_depo_19to24"));
			entity.setR17_fix_depo_over24(rs.getBigDecimal("r17_fix_depo_over24"));
			entity.setR17_cer_of_depo(rs.getBigDecimal("r17_cer_of_depo"));
			entity.setR17_total(rs.getBigDecimal("r17_total"));
			entity.setR17_pula_equivalent(rs.getBigDecimal("r17_pula_equivalent"));
			entity.setR17_avg_pula_equivalent(rs.getBigDecimal("r17_avg_pula_equivalent"));
			entity.setR18_foreign_curr_acc_by_curr(rs.getString("r18_foreign_curr_acc_by_curr"));
			entity.setR18_ex_rate_buy(rs.getBigDecimal("r18_ex_rate_buy"));
			entity.setR18_ex_rate_mid(rs.getBigDecimal("r18_ex_rate_mid"));
			entity.setR18_ex_rate_sell(rs.getBigDecimal("r18_ex_rate_sell"));
			entity.setR18_current(rs.getBigDecimal("r18_current"));
			entity.setR18_call(rs.getBigDecimal("r18_call"));
			entity.setR18_savings(rs.getBigDecimal("r18_savings"));
			entity.setR18_notice_0to31(rs.getBigDecimal("r18_notice_0to31"));
			entity.setR18_notice_32to88(rs.getBigDecimal("r18_notice_32to88"));
			entity.setR18_fix_depo_91_day_depo(rs.getBigDecimal("r18_fix_depo_91_day_depo"));
			entity.setR18_fix_depo_1to2(rs.getBigDecimal("r18_fix_depo_1to2"));
			entity.setR18_fix_depo_4to6(rs.getBigDecimal("r18_fix_depo_4to6"));
			entity.setR18_fix_depo_7to12(rs.getBigDecimal("r18_fix_depo_7to12"));
			entity.setR18_fix_depo_13to18(rs.getBigDecimal("r18_fix_depo_13to18"));
			entity.setR18_fix_depo_19to24(rs.getBigDecimal("r18_fix_depo_19to24"));
			entity.setR18_fix_depo_over24(rs.getBigDecimal("r18_fix_depo_over24"));
			entity.setR18_cer_of_depo(rs.getBigDecimal("r18_cer_of_depo"));
			entity.setR18_total(rs.getBigDecimal("r18_total"));
			entity.setR18_pula_equivalent(rs.getBigDecimal("r18_pula_equivalent"));
			entity.setR18_avg_pula_equivalent(rs.getBigDecimal("r18_avg_pula_equivalent"));
			entity.setR28_import(rs.getBigDecimal("r28_import"));
			entity.setR28_investment(rs.getBigDecimal("r28_investment"));
			entity.setR28_other(rs.getBigDecimal("r28_other"));
			entity.setR29_import(rs.getBigDecimal("r29_import"));
			entity.setR29_investment(rs.getBigDecimal("r29_investment"));
			entity.setR29_other(rs.getBigDecimal("r29_other"));
			entity.setR30_import(rs.getBigDecimal("r30_import"));
			entity.setR30_investment(rs.getBigDecimal("r30_investment"));
			entity.setR30_other(rs.getBigDecimal("r30_other"));
			entity.setR31_import(rs.getBigDecimal("r31_import"));
			entity.setR31_investment(rs.getBigDecimal("r31_investment"));
			entity.setR31_other(rs.getBigDecimal("r31_other"));
			entity.setR32_import(rs.getBigDecimal("r32_import"));
			entity.setR32_investment(rs.getBigDecimal("r32_investment"));
			entity.setR32_other(rs.getBigDecimal("r32_other"));
			entity.setR33_import(rs.getBigDecimal("r33_import"));
			entity.setR33_investment(rs.getBigDecimal("r33_investment"));
			entity.setR33_other(rs.getBigDecimal("r33_other"));
			entity.setR34_import(rs.getBigDecimal("r34_import"));
			entity.setR34_investment(rs.getBigDecimal("r34_investment"));
			entity.setR34_other(rs.getBigDecimal("r34_other"));
			entity.setR28_residents(rs.getBigDecimal("r28_residents"));
			entity.setR28_non_residents(rs.getBigDecimal("r28_non_residents"));
			entity.setR29_residents(rs.getBigDecimal("r29_residents"));
			entity.setR29_non_residents(rs.getBigDecimal("r29_non_residents"));
			entity.setR30_residents(rs.getBigDecimal("r30_residents"));
			entity.setR30_non_residents(rs.getBigDecimal("r30_non_residents"));
			entity.setR31_residents(rs.getBigDecimal("r31_residents"));
			entity.setR31_non_residents(rs.getBigDecimal("r31_non_residents"));
			entity.setR32_residents(rs.getBigDecimal("r32_residents"));
			entity.setR32_non_residents(rs.getBigDecimal("r32_non_residents"));
			entity.setR33_residents(rs.getBigDecimal("r33_residents"));
			entity.setR33_non_residents(rs.getBigDecimal("r33_non_residents"));
			entity.setR34_residents(rs.getBigDecimal("r34_residents"));
			entity.setR34_non_residents(rs.getBigDecimal("r34_non_residents"));
			entity.setReportDate(rs.getTimestamp("REPORT_DATE"));
			entity.setReportVersion(rs.getBigDecimal("REPORT_VERSION"));
			entity.setReport_frequency(rs.getString("report_frequency"));
			entity.setReport_code(rs.getString("report_code"));
			entity.setReport_desc(rs.getString("report_desc"));
			entity.setEntity_flg(rs.getString("entity_flg"));
			entity.setModify_flg(rs.getString("modify_flg"));
			entity.setDel_flg(rs.getString("del_flg"));
			return entity;
		}
	}

	// ------------------------------
	// ROW MAPPER FOR M_DEP3 DETAIL ENTITY
	// ------------------------------
	public static class M_DEP3_Detail_EntityRowMapper implements RowMapper<M_DEP3_Detail_Entity> {
		@Override
		public M_DEP3_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_DEP3_Detail_Entity entity = new M_DEP3_Detail_Entity();
			entity.setCustId(rs.getString("CUST_ID"));
			entity.setAcctNumber(rs.getString("ACCT_NUMBER"));
			entity.setAcctName(rs.getString("ACCT_NAME"));
			entity.setDataType(rs.getString("DATA_TYPE"));
			entity.setReportLabel(rs.getString("REPORT_LABEL"));
			entity.setReportAddlCriteria1(rs.getString("REPORT_ADDL_CRITERIA_1"));
			entity.setReportRemarks(rs.getString("REPORT_REMARKS"));
			entity.setModificationRemarks(rs.getString("MODIFICATION_REMARKS"));
			entity.setDataEntryVersion(rs.getString("DATA_ENTRY_VERSION"));
			entity.setAcctBalanceInpula(rs.getBigDecimal("ACCT_BALANCE_IN_PULA"));
			entity.setReportDate(rs.getTimestamp("REPORT_DATE"));
			entity.setReportName(rs.getString("REPORT_NAME"));
			entity.setCreateUser(rs.getString("CREATE_USER"));
			entity.setCreateTime(rs.getTimestamp("CREATE_TIME"));
			entity.setModifyUser(rs.getString("MODIFY_USER"));
			entity.setModifyTime(rs.getTimestamp("MODIFY_TIME"));
			entity.setVerifyUser(rs.getString("VERIFY_USER"));
			entity.setVerifyTime(rs.getTimestamp("VERIFY_TIME"));
			entity.setEntityFlg(rs.getString("ENTITY_FLG"));
			entity.setModifyFlg(rs.getString("MODIFY_FLG"));
			entity.setDelFlg(rs.getString("DEL_FLG"));
			entity.setCcy(rs.getString("CCY"));
			entity.setSegment(rs.getString("SEGMENT"));
			entity.setType(rs.getString("TYPE"));
			entity.setMatBuck1(rs.getString("MAT_BUCK_1"));
			entity.setExRateBuy(rs.getBigDecimal("EX_RATE_BUY"));
			entity.setExRateSell(rs.getBigDecimal("EX_RATE_SELL"));
			entity.setNotice0to31(rs.getBigDecimal("NOTICE_0TO31"));
			entity.setNotice32to88(rs.getBigDecimal("NOTICE_32TO88"));
			entity.setCerOfDepo(rs.getBigDecimal("CER_OF_DEPO"));
			entity.setImportValue(rs.getBigDecimal("IMPORT"));
			entity.setInvestment(rs.getBigDecimal("INVESTMENT"));
			entity.setOther(rs.getBigDecimal("OTHER"));
			entity.setResidents(rs.getBigDecimal("RESIDENTS"));
			entity.setNonResidents(rs.getBigDecimal("NON_RESIDENTS"));
			entity.setSno(rs.getObject("SNO") != null ? rs.getLong("SNO") : null);
			entity.setReportCode(rs.getString("REPORT_CODE"));
			return entity;
		}
	}

	// ------------------------------
	// ROW MAPPER FOR M_DEP3 ARCHIVAL SUMMARY
	// ------------------------------
	public static class M_DEP3_Archival_Summary_EntityRowMapper implements RowMapper<M_DEP3_Archival_Summary_Entity> {
		@Override
		public M_DEP3_Archival_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_DEP3_Archival_Summary_Entity entity = new M_DEP3_Archival_Summary_Entity();
			entity.setR11_foreign_curr_acc_by_curr(rs.getString("r11_foreign_curr_acc_by_curr"));
			entity.setR11_ex_rate_buy(rs.getBigDecimal("r11_ex_rate_buy"));
			entity.setR11_ex_rate_mid(rs.getBigDecimal("r11_ex_rate_mid"));
			entity.setR11_ex_rate_sell(rs.getBigDecimal("r11_ex_rate_sell"));
			entity.setR11_current(rs.getBigDecimal("r11_current"));
			entity.setR11_call(rs.getBigDecimal("r11_call"));
			entity.setR11_savings(rs.getBigDecimal("r11_savings"));
			entity.setR11_notice_0to31(rs.getBigDecimal("r11_notice_0to31"));
			entity.setR11_notice_32to88(rs.getBigDecimal("r11_notice_32to88"));
			entity.setR11_fix_depo_91_day_depo(rs.getBigDecimal("r11_fix_depo_91_day_depo"));
			entity.setR11_fix_depo_1to2(rs.getBigDecimal("r11_fix_depo_1to2"));
			entity.setR11_fix_depo_4to6(rs.getBigDecimal("r11_fix_depo_4to6"));
			entity.setR11_fix_depo_7to12(rs.getBigDecimal("r11_fix_depo_7to12"));
			entity.setR11_fix_depo_13to18(rs.getBigDecimal("r11_fix_depo_13to18"));
			entity.setR11_fix_depo_19to24(rs.getBigDecimal("r11_fix_depo_19to24"));
			entity.setR11_fix_depo_over24(rs.getBigDecimal("r11_fix_depo_over24"));
			entity.setR11_cer_of_depo(rs.getBigDecimal("r11_cer_of_depo"));
			entity.setR11_total(rs.getBigDecimal("r11_total"));
			entity.setR11_pula_equivalent(rs.getBigDecimal("r11_pula_equivalent"));
			entity.setR11_avg_pula_equivalent(rs.getBigDecimal("r11_avg_pula_equivalent"));
			entity.setR12_foreign_curr_acc_by_curr(rs.getString("r12_foreign_curr_acc_by_curr"));
			entity.setR12_ex_rate_buy(rs.getBigDecimal("r12_ex_rate_buy"));
			entity.setR12_ex_rate_mid(rs.getBigDecimal("r12_ex_rate_mid"));
			entity.setR12_ex_rate_sell(rs.getBigDecimal("r12_ex_rate_sell"));
			entity.setR12_current(rs.getBigDecimal("r12_current"));
			entity.setR12_call(rs.getBigDecimal("r12_call"));
			entity.setR12_savings(rs.getBigDecimal("r12_savings"));
			entity.setR12_notice_0to31(rs.getBigDecimal("r12_notice_0to31"));
			entity.setR12_notice_32to88(rs.getBigDecimal("r12_notice_32to88"));
			entity.setR12_fix_depo_91_day_depo(rs.getBigDecimal("r12_fix_depo_91_day_depo"));
			entity.setR12_fix_depo_1to2(rs.getBigDecimal("r12_fix_depo_1to2"));
			entity.setR12_fix_depo_4to6(rs.getBigDecimal("r12_fix_depo_4to6"));
			entity.setR12_fix_depo_7to12(rs.getBigDecimal("r12_fix_depo_7to12"));
			entity.setR12_fix_depo_13to18(rs.getBigDecimal("r12_fix_depo_13to18"));
			entity.setR12_fix_depo_19to24(rs.getBigDecimal("r12_fix_depo_19to24"));
			entity.setR12_fix_depo_over24(rs.getBigDecimal("r12_fix_depo_over24"));
			entity.setR12_cer_of_depo(rs.getBigDecimal("r12_cer_of_depo"));
			entity.setR12_total(rs.getBigDecimal("r12_total"));
			entity.setR12_pula_equivalent(rs.getBigDecimal("r12_pula_equivalent"));
			entity.setR12_avg_pula_equivalent(rs.getBigDecimal("r12_avg_pula_equivalent"));
			entity.setR13_foreign_curr_acc_by_curr(rs.getString("r13_foreign_curr_acc_by_curr"));
			entity.setR13_ex_rate_buy(rs.getBigDecimal("r13_ex_rate_buy"));
			entity.setR13_ex_rate_mid(rs.getBigDecimal("r13_ex_rate_mid"));
			entity.setR13_ex_rate_sell(rs.getBigDecimal("r13_ex_rate_sell"));
			entity.setR13_current(rs.getBigDecimal("r13_current"));
			entity.setR13_call(rs.getBigDecimal("r13_call"));
			entity.setR13_savings(rs.getBigDecimal("r13_savings"));
			entity.setR13_notice_0to31(rs.getBigDecimal("r13_notice_0to31"));
			entity.setR13_notice_32to88(rs.getBigDecimal("r13_notice_32to88"));
			entity.setR13_fix_depo_91_day_depo(rs.getBigDecimal("r13_fix_depo_91_day_depo"));
			entity.setR13_fix_depo_1to2(rs.getBigDecimal("r13_fix_depo_1to2"));
			entity.setR13_fix_depo_4to6(rs.getBigDecimal("r13_fix_depo_4to6"));
			entity.setR13_fix_depo_7to12(rs.getBigDecimal("r13_fix_depo_7to12"));
			entity.setR13_fix_depo_13to18(rs.getBigDecimal("r13_fix_depo_13to18"));
			entity.setR13_fix_depo_19to24(rs.getBigDecimal("r13_fix_depo_19to24"));
			entity.setR13_fix_depo_over24(rs.getBigDecimal("r13_fix_depo_over24"));
			entity.setR13_cer_of_depo(rs.getBigDecimal("r13_cer_of_depo"));
			entity.setR13_total(rs.getBigDecimal("r13_total"));
			entity.setR13_pula_equivalent(rs.getBigDecimal("r13_pula_equivalent"));
			entity.setR13_avg_pula_equivalent(rs.getBigDecimal("r13_avg_pula_equivalent"));
			entity.setR14_foreign_curr_acc_by_curr(rs.getString("r14_foreign_curr_acc_by_curr"));
			entity.setR14_ex_rate_buy(rs.getBigDecimal("r14_ex_rate_buy"));
			entity.setR14_ex_rate_mid(rs.getBigDecimal("r14_ex_rate_mid"));
			entity.setR14_ex_rate_sell(rs.getBigDecimal("r14_ex_rate_sell"));
			entity.setR14_current(rs.getBigDecimal("r14_current"));
			entity.setR14_call(rs.getBigDecimal("r14_call"));
			entity.setR14_savings(rs.getBigDecimal("r14_savings"));
			entity.setR14_notice_0to31(rs.getBigDecimal("r14_notice_0to31"));
			entity.setR14_notice_32to88(rs.getBigDecimal("r14_notice_32to88"));
			entity.setR14_fix_depo_91_day_depo(rs.getBigDecimal("r14_fix_depo_91_day_depo"));
			entity.setR14_fix_depo_1to2(rs.getBigDecimal("r14_fix_depo_1to2"));
			entity.setR14_fix_depo_4to6(rs.getBigDecimal("r14_fix_depo_4to6"));
			entity.setR14_fix_depo_7to12(rs.getBigDecimal("r14_fix_depo_7to12"));
			entity.setR14_fix_depo_13to18(rs.getBigDecimal("r14_fix_depo_13to18"));
			entity.setR14_fix_depo_19to24(rs.getBigDecimal("r14_fix_depo_19to24"));
			entity.setR14_fix_depo_over24(rs.getBigDecimal("r14_fix_depo_over24"));
			entity.setR14_cer_of_depo(rs.getBigDecimal("r14_cer_of_depo"));
			entity.setR14_total(rs.getBigDecimal("r14_total"));
			entity.setR14_pula_equivalent(rs.getBigDecimal("r14_pula_equivalent"));
			entity.setR14_avg_pula_equivalent(rs.getBigDecimal("r14_avg_pula_equivalent"));
			entity.setR15_foreign_curr_acc_by_curr(rs.getString("r15_foreign_curr_acc_by_curr"));
			entity.setR15_ex_rate_buy(rs.getBigDecimal("r15_ex_rate_buy"));
			entity.setR15_ex_rate_mid(rs.getBigDecimal("r15_ex_rate_mid"));
			entity.setR15_ex_rate_sell(rs.getBigDecimal("r15_ex_rate_sell"));
			entity.setR15_current(rs.getBigDecimal("r15_current"));
			entity.setR15_call(rs.getBigDecimal("r15_call"));
			entity.setR15_savings(rs.getBigDecimal("r15_savings"));
			entity.setR15_notice_0to31(rs.getBigDecimal("r15_notice_0to31"));
			entity.setR15_notice_32to88(rs.getBigDecimal("r15_notice_32to88"));
			entity.setR15_fix_depo_91_day_depo(rs.getBigDecimal("r15_fix_depo_91_day_depo"));
			entity.setR15_fix_depo_1to2(rs.getBigDecimal("r15_fix_depo_1to2"));
			entity.setR15_fix_depo_4to6(rs.getBigDecimal("r15_fix_depo_4to6"));
			entity.setR15_fix_depo_7to12(rs.getBigDecimal("r15_fix_depo_7to12"));
			entity.setR15_fix_depo_13to18(rs.getBigDecimal("r15_fix_depo_13to18"));
			entity.setR15_fix_depo_19to24(rs.getBigDecimal("r15_fix_depo_19to24"));
			entity.setR15_fix_depo_over24(rs.getBigDecimal("r15_fix_depo_over24"));
			entity.setR15_cer_of_depo(rs.getBigDecimal("r15_cer_of_depo"));
			entity.setR15_total(rs.getBigDecimal("r15_total"));
			entity.setR15_pula_equivalent(rs.getBigDecimal("r15_pula_equivalent"));
			entity.setR15_avg_pula_equivalent(rs.getBigDecimal("r15_avg_pula_equivalent"));
			entity.setR16_foreign_curr_acc_by_curr(rs.getString("r16_foreign_curr_acc_by_curr"));
			entity.setR16_ex_rate_buy(rs.getBigDecimal("r16_ex_rate_buy"));
			entity.setR16_ex_rate_mid(rs.getBigDecimal("r16_ex_rate_mid"));
			entity.setR16_ex_rate_sell(rs.getBigDecimal("r16_ex_rate_sell"));
			entity.setR16_current(rs.getBigDecimal("r16_current"));
			entity.setR16_call(rs.getBigDecimal("r16_call"));
			entity.setR16_savings(rs.getBigDecimal("r16_savings"));
			entity.setR16_notice_0to31(rs.getBigDecimal("r16_notice_0to31"));
			entity.setR16_notice_32to88(rs.getBigDecimal("r16_notice_32to88"));
			entity.setR16_fix_depo_91_day_depo(rs.getBigDecimal("r16_fix_depo_91_day_depo"));
			entity.setR16_fix_depo_1to2(rs.getBigDecimal("r16_fix_depo_1to2"));
			entity.setR16_fix_depo_4to6(rs.getBigDecimal("r16_fix_depo_4to6"));
			entity.setR16_fix_depo_7to12(rs.getBigDecimal("r16_fix_depo_7to12"));
			entity.setR16_fix_depo_13to18(rs.getBigDecimal("r16_fix_depo_13to18"));
			entity.setR16_fix_depo_19to24(rs.getBigDecimal("r16_fix_depo_19to24"));
			entity.setR16_fix_depo_over24(rs.getBigDecimal("r16_fix_depo_over24"));
			entity.setR16_cer_of_depo(rs.getBigDecimal("r16_cer_of_depo"));
			entity.setR16_total(rs.getBigDecimal("r16_total"));
			entity.setR16_pula_equivalent(rs.getBigDecimal("r16_pula_equivalent"));
			entity.setR16_avg_pula_equivalent(rs.getBigDecimal("r16_avg_pula_equivalent"));
			entity.setR17_foreign_curr_acc_by_curr(rs.getString("r17_foreign_curr_acc_by_curr"));
			entity.setR17_ex_rate_buy(rs.getBigDecimal("r17_ex_rate_buy"));
			entity.setR17_ex_rate_mid(rs.getBigDecimal("r17_ex_rate_mid"));
			entity.setR17_ex_rate_sell(rs.getBigDecimal("r17_ex_rate_sell"));
			entity.setR17_current(rs.getBigDecimal("r17_current"));
			entity.setR17_call(rs.getBigDecimal("r17_call"));
			entity.setR17_savings(rs.getBigDecimal("r17_savings"));
			entity.setR17_notice_0to31(rs.getBigDecimal("r17_notice_0to31"));
			entity.setR17_notice_32to88(rs.getBigDecimal("r17_notice_32to88"));
			entity.setR17_fix_depo_91_day_depo(rs.getBigDecimal("r17_fix_depo_91_day_depo"));
			entity.setR17_fix_depo_1to2(rs.getBigDecimal("r17_fix_depo_1to2"));
			entity.setR17_fix_depo_4to6(rs.getBigDecimal("r17_fix_depo_4to6"));
			entity.setR17_fix_depo_7to12(rs.getBigDecimal("r17_fix_depo_7to12"));
			entity.setR17_fix_depo_13to18(rs.getBigDecimal("r17_fix_depo_13to18"));
			entity.setR17_fix_depo_19to24(rs.getBigDecimal("r17_fix_depo_19to24"));
			entity.setR17_fix_depo_over24(rs.getBigDecimal("r17_fix_depo_over24"));
			entity.setR17_cer_of_depo(rs.getBigDecimal("r17_cer_of_depo"));
			entity.setR17_total(rs.getBigDecimal("r17_total"));
			entity.setR17_pula_equivalent(rs.getBigDecimal("r17_pula_equivalent"));
			entity.setR17_avg_pula_equivalent(rs.getBigDecimal("r17_avg_pula_equivalent"));
			entity.setR18_foreign_curr_acc_by_curr(rs.getString("r18_foreign_curr_acc_by_curr"));
			entity.setR18_ex_rate_buy(rs.getBigDecimal("r18_ex_rate_buy"));
			entity.setR18_ex_rate_mid(rs.getBigDecimal("r18_ex_rate_mid"));
			entity.setR18_ex_rate_sell(rs.getBigDecimal("r18_ex_rate_sell"));
			entity.setR18_current(rs.getBigDecimal("r18_current"));
			entity.setR18_call(rs.getBigDecimal("r18_call"));
			entity.setR18_savings(rs.getBigDecimal("r18_savings"));
			entity.setR18_notice_0to31(rs.getBigDecimal("r18_notice_0to31"));
			entity.setR18_notice_32to88(rs.getBigDecimal("r18_notice_32to88"));
			entity.setR18_fix_depo_91_day_depo(rs.getBigDecimal("r18_fix_depo_91_day_depo"));
			entity.setR18_fix_depo_1to2(rs.getBigDecimal("r18_fix_depo_1to2"));
			entity.setR18_fix_depo_4to6(rs.getBigDecimal("r18_fix_depo_4to6"));
			entity.setR18_fix_depo_7to12(rs.getBigDecimal("r18_fix_depo_7to12"));
			entity.setR18_fix_depo_13to18(rs.getBigDecimal("r18_fix_depo_13to18"));
			entity.setR18_fix_depo_19to24(rs.getBigDecimal("r18_fix_depo_19to24"));
			entity.setR18_fix_depo_over24(rs.getBigDecimal("r18_fix_depo_over24"));
			entity.setR18_cer_of_depo(rs.getBigDecimal("r18_cer_of_depo"));
			entity.setR18_total(rs.getBigDecimal("r18_total"));
			entity.setR18_pula_equivalent(rs.getBigDecimal("r18_pula_equivalent"));
			entity.setR18_avg_pula_equivalent(rs.getBigDecimal("r18_avg_pula_equivalent"));
			entity.setR28_import(rs.getBigDecimal("r28_import"));
			entity.setR28_investment(rs.getBigDecimal("r28_investment"));
			entity.setR28_other(rs.getBigDecimal("r28_other"));
			entity.setR29_import(rs.getBigDecimal("r29_import"));
			entity.setR29_investment(rs.getBigDecimal("r29_investment"));
			entity.setR29_other(rs.getBigDecimal("r29_other"));
			entity.setR30_import(rs.getBigDecimal("r30_import"));
			entity.setR30_investment(rs.getBigDecimal("r30_investment"));
			entity.setR30_other(rs.getBigDecimal("r30_other"));
			entity.setR31_import(rs.getBigDecimal("r31_import"));
			entity.setR31_investment(rs.getBigDecimal("r31_investment"));
			entity.setR31_other(rs.getBigDecimal("r31_other"));
			entity.setR32_import(rs.getBigDecimal("r32_import"));
			entity.setR32_investment(rs.getBigDecimal("r32_investment"));
			entity.setR32_other(rs.getBigDecimal("r32_other"));
			entity.setR33_import(rs.getBigDecimal("r33_import"));
			entity.setR33_investment(rs.getBigDecimal("r33_investment"));
			entity.setR33_other(rs.getBigDecimal("r33_other"));
			entity.setR34_import(rs.getBigDecimal("r34_import"));
			entity.setR34_investment(rs.getBigDecimal("r34_investment"));
			entity.setR34_other(rs.getBigDecimal("r34_other"));
			entity.setR28_residents(rs.getBigDecimal("r28_residents"));
			entity.setR28_non_residents(rs.getBigDecimal("r28_non_residents"));
			entity.setR29_residents(rs.getBigDecimal("r29_residents"));
			entity.setR29_non_residents(rs.getBigDecimal("r29_non_residents"));
			entity.setR30_residents(rs.getBigDecimal("r30_residents"));
			entity.setR30_non_residents(rs.getBigDecimal("r30_non_residents"));
			entity.setR31_residents(rs.getBigDecimal("r31_residents"));
			entity.setR31_non_residents(rs.getBigDecimal("r31_non_residents"));
			entity.setR32_residents(rs.getBigDecimal("r32_residents"));
			entity.setR32_non_residents(rs.getBigDecimal("r32_non_residents"));
			entity.setR33_residents(rs.getBigDecimal("r33_residents"));
			entity.setR33_non_residents(rs.getBigDecimal("r33_non_residents"));
			entity.setR34_residents(rs.getBigDecimal("r34_residents"));
			entity.setR34_non_residents(rs.getBigDecimal("r34_non_residents"));
			entity.setReportDate(rs.getTimestamp("REPORT_DATE"));
			entity.setReportVersion(rs.getBigDecimal("REPORT_VERSION"));
			entity.setReportResubDate(rs.getTimestamp("REPORT_RESUBDATE"));
			entity.setReport_frequency(rs.getString("report_frequency"));
			entity.setReport_code(rs.getString("report_code"));
			entity.setReport_desc(rs.getString("report_desc"));
			entity.setEntity_flg(rs.getString("entity_flg"));
			entity.setModify_flg(rs.getString("modify_flg"));
			entity.setDel_flg(rs.getString("del_flg"));
			return entity;
		}
	}

	// ------------------------------
	// ROW MAPPER FOR M_DEP3 ARCHIVAL DETAIL
	// ------------------------------
	public static class M_DEP3_Archival_Detail_EntityRowMapper implements RowMapper<M_DEP3_Archival_Detail_Entity> {
		@Override
		public M_DEP3_Archival_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_DEP3_Archival_Detail_Entity entity = new M_DEP3_Archival_Detail_Entity();
			entity.setCustId(rs.getString("CUST_ID"));
			entity.setAcctNumber(rs.getString("ACCT_NUMBER"));
			entity.setAcctName(rs.getString("ACCT_NAME"));
			entity.setDataType(rs.getString("DATA_TYPE"));
			entity.setReportLabel(rs.getString("REPORT_LABEL"));
			entity.setReportAddlCriteria1(rs.getString("REPORT_ADDL_CRITERIA_1"));
			entity.setReportRemarks(rs.getString("REPORT_REMARKS"));
			entity.setModificationRemarks(rs.getString("MODIFICATION_REMARKS"));
			entity.setDataEntryVersion(rs.getString("DATA_ENTRY_VERSION"));
			entity.setAcctBalanceInpula(rs.getBigDecimal("ACCT_BALANCE_IN_PULA"));
			entity.setReportDate(rs.getTimestamp("REPORT_DATE"));
			entity.setReportName(rs.getString("REPORT_NAME"));
			entity.setCreateUser(rs.getString("CREATE_USER"));
			entity.setCreateTime(rs.getTimestamp("CREATE_TIME"));
			entity.setModifyUser(rs.getString("MODIFY_USER"));
			entity.setModifyTime(rs.getTimestamp("MODIFY_TIME"));
			entity.setVerifyUser(rs.getString("VERIFY_USER"));
			entity.setVerifyTime(rs.getTimestamp("VERIFY_TIME"));
			entity.setEntityFlg(rs.getString("ENTITY_FLG"));
			entity.setModifyFlg(rs.getString("MODIFY_FLG"));
			entity.setDelFlg(rs.getString("DEL_FLG"));
			entity.setCcy(rs.getString("CCY"));
			entity.setSegment(rs.getString("SEGMENT"));
			entity.setType(rs.getString("TYPE"));
			entity.setMatBuck1(rs.getString("MAT_BUCK_1"));
			entity.setExRateBuy(rs.getBigDecimal("EX_RATE_BUY"));
			entity.setExRateSell(rs.getBigDecimal("EX_RATE_SELL"));
			entity.setNotice0to31(rs.getBigDecimal("NOTICE_0TO31"));
			entity.setNotice32to88(rs.getBigDecimal("NOTICE_32TO88"));
			entity.setCerOfDepo(rs.getBigDecimal("CER_OF_DEPO"));
			entity.setImportValue(rs.getBigDecimal("IMPORT"));
			entity.setInvestment(rs.getBigDecimal("INVESTMENT"));
			entity.setOther(rs.getBigDecimal("OTHER"));
			entity.setResidents(rs.getBigDecimal("RESIDENTS"));
			entity.setNonResidents(rs.getBigDecimal("NON_RESIDENTS"));
			entity.setSno(rs.getObject("SNO") != null ? rs.getLong("SNO") : null);
			entity.setReportCode(rs.getString("REPORT_CODE"));
			return entity;
		}
	}

	// ------------------------------
	// ROW MAPPER FOR M_DEP3 MANUAL SUMMARY
	// ------------------------------
	public static class M_DEP3_Manual_Summary_EntityRowMapper implements RowMapper<M_DEP3_Manual_Summary_Entity> {
		@Override
		public M_DEP3_Manual_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_DEP3_Manual_Summary_Entity entity = new M_DEP3_Manual_Summary_Entity();
			entity.setReport_date(rs.getTimestamp("report_date"));
			entity.setReport_version(rs.getBigDecimal("report_version"));
			entity.setReport_frequency(rs.getString("report_frequency"));
			entity.setReport_code(rs.getString("report_code"));
			entity.setReport_desc(rs.getString("report_desc"));
			entity.setEntity_flg(rs.getString("entity_flg"));
			entity.setModify_flg(rs.getString("modify_flg"));
			entity.setDel_flg(rs.getString("del_flg"));
			entity.setR11_ex_rate_buy(rs.getBigDecimal("r11_ex_rate_buy"));
			entity.setR11_ex_rate_mid(rs.getBigDecimal("r11_ex_rate_mid"));
			entity.setR11_ex_rate_sell(rs.getBigDecimal("r11_ex_rate_sell"));
			entity.setR11_notice_0to31(rs.getBigDecimal("r11_notice_0to31"));
			entity.setR11_notice_32to88(rs.getBigDecimal("r11_notice_32to88"));
			entity.setR11_cer_of_depo(rs.getBigDecimal("r11_cer_of_depo"));
			entity.setR12_ex_rate_buy(rs.getBigDecimal("r12_ex_rate_buy"));
			entity.setR12_ex_rate_mid(rs.getBigDecimal("r12_ex_rate_mid"));
			entity.setR12_ex_rate_sell(rs.getBigDecimal("r12_ex_rate_sell"));
			entity.setR12_notice_0to31(rs.getBigDecimal("r12_notice_0to31"));
			entity.setR12_notice_32to88(rs.getBigDecimal("r12_notice_32to88"));
			entity.setR12_cer_of_depo(rs.getBigDecimal("r12_cer_of_depo"));
			entity.setR13_ex_rate_buy(rs.getBigDecimal("r13_ex_rate_buy"));
			entity.setR13_ex_rate_mid(rs.getBigDecimal("r13_ex_rate_mid"));
			entity.setR13_ex_rate_sell(rs.getBigDecimal("r13_ex_rate_sell"));
			entity.setR13_notice_0to31(rs.getBigDecimal("r13_notice_0to31"));
			entity.setR13_notice_32to88(rs.getBigDecimal("r13_notice_32to88"));
			entity.setR13_cer_of_depo(rs.getBigDecimal("r13_cer_of_depo"));
			entity.setR14_ex_rate_buy(rs.getBigDecimal("r14_ex_rate_buy"));
			entity.setR14_ex_rate_mid(rs.getBigDecimal("r14_ex_rate_mid"));
			entity.setR14_ex_rate_sell(rs.getBigDecimal("r14_ex_rate_sell"));
			entity.setR14_notice_0to31(rs.getBigDecimal("r14_notice_0to31"));
			entity.setR14_notice_32to88(rs.getBigDecimal("r14_notice_32to88"));
			entity.setR14_cer_of_depo(rs.getBigDecimal("r14_cer_of_depo"));
			entity.setR15_ex_rate_buy(rs.getBigDecimal("r15_ex_rate_buy"));
			entity.setR15_ex_rate_mid(rs.getBigDecimal("r15_ex_rate_mid"));
			entity.setR15_ex_rate_sell(rs.getBigDecimal("r15_ex_rate_sell"));
			entity.setR15_notice_0to31(rs.getBigDecimal("r15_notice_0to31"));
			entity.setR15_notice_32to88(rs.getBigDecimal("r15_notice_32to88"));
			entity.setR15_cer_of_depo(rs.getBigDecimal("r15_cer_of_depo"));
			entity.setR16_ex_rate_buy(rs.getBigDecimal("r16_ex_rate_buy"));
			entity.setR16_ex_rate_mid(rs.getBigDecimal("r16_ex_rate_mid"));
			entity.setR16_ex_rate_sell(rs.getBigDecimal("r16_ex_rate_sell"));
			entity.setR16_notice_0to31(rs.getBigDecimal("r16_notice_0to31"));
			entity.setR16_notice_32to88(rs.getBigDecimal("r16_notice_32to88"));
			entity.setR16_cer_of_depo(rs.getBigDecimal("r16_cer_of_depo"));
			entity.setR18_notice_0to31(rs.getBigDecimal("r18_notice_0to31"));
			entity.setR18_notice_32to88(rs.getBigDecimal("r18_notice_32to88"));
			entity.setR18_cer_of_depo(rs.getBigDecimal("r18_cer_of_depo"));
			entity.setR28_import(rs.getBigDecimal("r28_import"));
			entity.setR28_investment(rs.getBigDecimal("r28_investment"));
			entity.setR28_other(rs.getBigDecimal("r28_other"));
			entity.setR29_import(rs.getBigDecimal("r29_import"));
			entity.setR29_investment(rs.getBigDecimal("r29_investment"));
			entity.setR29_other(rs.getBigDecimal("r29_other"));
			entity.setR30_import(rs.getBigDecimal("r30_import"));
			entity.setR30_investment(rs.getBigDecimal("r30_investment"));
			entity.setR30_other(rs.getBigDecimal("r30_other"));
			entity.setR31_import(rs.getBigDecimal("r31_import"));
			entity.setR31_investment(rs.getBigDecimal("r31_investment"));
			entity.setR31_other(rs.getBigDecimal("r31_other"));
			entity.setR32_import(rs.getBigDecimal("r32_import"));
			entity.setR32_investment(rs.getBigDecimal("r32_investment"));
			entity.setR32_other(rs.getBigDecimal("r32_other"));
			entity.setR33_import(rs.getBigDecimal("r33_import"));
			entity.setR33_investment(rs.getBigDecimal("r33_investment"));
			entity.setR33_other(rs.getBigDecimal("r33_other"));
			entity.setR34_import(rs.getBigDecimal("r34_import"));
			entity.setR34_investment(rs.getBigDecimal("r34_investment"));
			entity.setR34_other(rs.getBigDecimal("r34_other"));
			entity.setR28_residents(rs.getBigDecimal("r28_residents"));
			entity.setR28_non_residents(rs.getBigDecimal("r28_non_residents"));
			entity.setR29_residents(rs.getBigDecimal("r29_residents"));
			entity.setR29_non_residents(rs.getBigDecimal("r29_non_residents"));
			entity.setR30_residents(rs.getBigDecimal("r30_residents"));
			entity.setR30_non_residents(rs.getBigDecimal("r30_non_residents"));
			entity.setR31_residents(rs.getBigDecimal("r31_residents"));
			entity.setR31_non_residents(rs.getBigDecimal("r31_non_residents"));
			entity.setR32_residents(rs.getBigDecimal("r32_residents"));
			entity.setR32_non_residents(rs.getBigDecimal("r32_non_residents"));
			entity.setR33_residents(rs.getBigDecimal("r33_residents"));
			entity.setR33_non_residents(rs.getBigDecimal("r33_non_residents"));
			entity.setR34_residents(rs.getBigDecimal("r34_residents"));
			entity.setR34_non_residents(rs.getBigDecimal("r34_non_residents"));
			return entity;
		}
	}

	// ------------------------------
	// ROW MAPPER FOR M_DEP3 MANUAL ARCHIVAL SUMMARY
	// ------------------------------
	public static class M_DEP3_Manual_Archival_Summary_EntityRowMapper
			implements RowMapper<M_DEP3_Manual_Archival_Summary_Entity> {
		@Override
		public M_DEP3_Manual_Archival_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_DEP3_Manual_Archival_Summary_Entity entity = new M_DEP3_Manual_Archival_Summary_Entity();
			entity.setReport_date(rs.getTimestamp("report_date"));
			entity.setReport_version(rs.getBigDecimal("report_version"));
			entity.setReport_frequency(rs.getString("report_frequency"));
			entity.setReport_code(rs.getString("report_code"));
			entity.setReport_desc(rs.getString("report_desc"));
			entity.setEntity_flg(rs.getString("entity_flg"));
			entity.setModify_flg(rs.getString("modify_flg"));
			entity.setDel_flg(rs.getString("del_flg"));
			entity.setR11_ex_rate_buy(rs.getBigDecimal("r11_ex_rate_buy"));
			entity.setR11_ex_rate_mid(rs.getBigDecimal("r11_ex_rate_mid"));
			entity.setR11_ex_rate_sell(rs.getBigDecimal("r11_ex_rate_sell"));
			entity.setR11_notice_0to31(rs.getBigDecimal("r11_notice_0to31"));
			entity.setR11_notice_32to88(rs.getBigDecimal("r11_notice_32to88"));
			entity.setR11_cer_of_depo(rs.getBigDecimal("r11_cer_of_depo"));
			entity.setR12_ex_rate_buy(rs.getBigDecimal("r12_ex_rate_buy"));
			entity.setR12_ex_rate_mid(rs.getBigDecimal("r12_ex_rate_mid"));
			entity.setR12_ex_rate_sell(rs.getBigDecimal("r12_ex_rate_sell"));
			entity.setR12_notice_0to31(rs.getBigDecimal("r12_notice_0to31"));
			entity.setR12_notice_32to88(rs.getBigDecimal("r12_notice_32to88"));
			entity.setR12_cer_of_depo(rs.getBigDecimal("r12_cer_of_depo"));
			entity.setR13_ex_rate_buy(rs.getBigDecimal("r13_ex_rate_buy"));
			entity.setR13_ex_rate_mid(rs.getBigDecimal("r13_ex_rate_mid"));
			entity.setR13_ex_rate_sell(rs.getBigDecimal("r13_ex_rate_sell"));
			entity.setR13_notice_0to31(rs.getBigDecimal("r13_notice_0to31"));
			entity.setR13_notice_32to88(rs.getBigDecimal("r13_notice_32to88"));
			entity.setR13_cer_of_depo(rs.getBigDecimal("r13_cer_of_depo"));
			entity.setR14_ex_rate_buy(rs.getBigDecimal("r14_ex_rate_buy"));
			entity.setR14_ex_rate_mid(rs.getBigDecimal("r14_ex_rate_mid"));
			entity.setR14_ex_rate_sell(rs.getBigDecimal("r14_ex_rate_sell"));
			entity.setR14_notice_0to31(rs.getBigDecimal("r14_notice_0to31"));
			entity.setR14_notice_32to88(rs.getBigDecimal("r14_notice_32to88"));
			entity.setR14_cer_of_depo(rs.getBigDecimal("r14_cer_of_depo"));
			entity.setR15_ex_rate_buy(rs.getBigDecimal("r15_ex_rate_buy"));
			entity.setR15_ex_rate_mid(rs.getBigDecimal("r15_ex_rate_mid"));
			entity.setR15_ex_rate_sell(rs.getBigDecimal("r15_ex_rate_sell"));
			entity.setR15_notice_0to31(rs.getBigDecimal("r15_notice_0to31"));
			entity.setR15_notice_32to88(rs.getBigDecimal("r15_notice_32to88"));
			entity.setR15_cer_of_depo(rs.getBigDecimal("r15_cer_of_depo"));
			entity.setR16_ex_rate_buy(rs.getBigDecimal("r16_ex_rate_buy"));
			entity.setR16_ex_rate_mid(rs.getBigDecimal("r16_ex_rate_mid"));
			entity.setR16_ex_rate_sell(rs.getBigDecimal("r16_ex_rate_sell"));
			entity.setR16_notice_0to31(rs.getBigDecimal("r16_notice_0to31"));
			entity.setR16_notice_32to88(rs.getBigDecimal("r16_notice_32to88"));
			entity.setR16_cer_of_depo(rs.getBigDecimal("r16_cer_of_depo"));
			entity.setR18_notice_0to31(rs.getBigDecimal("r18_notice_0to31"));
			entity.setR18_notice_32to88(rs.getBigDecimal("r18_notice_32to88"));
			entity.setR18_cer_of_depo(rs.getBigDecimal("r18_cer_of_depo"));
			entity.setR28_import(rs.getBigDecimal("r28_import"));
			entity.setR28_investment(rs.getBigDecimal("r28_investment"));
			entity.setR28_other(rs.getBigDecimal("r28_other"));
			entity.setR29_import(rs.getBigDecimal("r29_import"));
			entity.setR29_investment(rs.getBigDecimal("r29_investment"));
			entity.setR29_other(rs.getBigDecimal("r29_other"));
			entity.setR30_import(rs.getBigDecimal("r30_import"));
			entity.setR30_investment(rs.getBigDecimal("r30_investment"));
			entity.setR30_other(rs.getBigDecimal("r30_other"));
			entity.setR31_import(rs.getBigDecimal("r31_import"));
			entity.setR31_investment(rs.getBigDecimal("r31_investment"));
			entity.setR31_other(rs.getBigDecimal("r31_other"));
			entity.setR32_import(rs.getBigDecimal("r32_import"));
			entity.setR32_investment(rs.getBigDecimal("r32_investment"));
			entity.setR32_other(rs.getBigDecimal("r32_other"));
			entity.setR33_import(rs.getBigDecimal("r33_import"));
			entity.setR33_investment(rs.getBigDecimal("r33_investment"));
			entity.setR33_other(rs.getBigDecimal("r33_other"));
			entity.setR34_import(rs.getBigDecimal("r34_import"));
			entity.setR34_investment(rs.getBigDecimal("r34_investment"));
			entity.setR34_other(rs.getBigDecimal("r34_other"));
			entity.setR28_residents(rs.getBigDecimal("r28_residents"));
			entity.setR28_non_residents(rs.getBigDecimal("r28_non_residents"));
			entity.setR29_residents(rs.getBigDecimal("r29_residents"));
			entity.setR29_non_residents(rs.getBigDecimal("r29_non_residents"));
			entity.setR30_residents(rs.getBigDecimal("r30_residents"));
			entity.setR30_non_residents(rs.getBigDecimal("r30_non_residents"));
			entity.setR31_residents(rs.getBigDecimal("r31_residents"));
			entity.setR31_non_residents(rs.getBigDecimal("r31_non_residents"));
			entity.setR32_residents(rs.getBigDecimal("r32_residents"));
			entity.setR32_non_residents(rs.getBigDecimal("r32_non_residents"));
			entity.setR33_residents(rs.getBigDecimal("r33_residents"));
			entity.setR33_non_residents(rs.getBigDecimal("r33_non_residents"));
			entity.setR34_residents(rs.getBigDecimal("r34_residents"));
			entity.setR34_non_residents(rs.getBigDecimal("r34_non_residents"));
			return entity;
		}
	}

}