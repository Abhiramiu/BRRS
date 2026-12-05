package com.bornfire.brrs.services;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.ui.Model;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;

import com.bornfire.brrs.entities.UserProfileRep;

@Service
@Transactional

public class BRRS_M_CA3_ReportService {
	private static final Logger logger = LoggerFactory.getLogger(BRRS_M_CA3_ReportService.class);

	@Autowired
	private Environment env;

	@Autowired
	AuditService auditService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	UserProfileRep userProfileRep;
	
	SimpleDateFormat dateformat = new SimpleDateFormat("dd-MMM-yyyy");

	// =========================================================
	// JDBC QUERY METHODS
	// =========================================================

	public List<M_CA3_Summary_Entity> getSummaryByDate(Date reportDate) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_SUMMARYTABLE WHERE REPORT_DATE = ?",
			new Object[]{reportDate}, new M_CA3SummaryRowMapper());
	}

	public List<M_CA3_Detail_Entity> getDetailByDate(Date reportDate) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_DETAILTABLE WHERE REPORT_DATE = ?",
			new Object[]{reportDate}, new M_CA3DetailRowMapper());
	}

	public List<M_CA3_Archival_Summary_Entity> getArchivalSummaryByDateAndVersion(Date reportDate, BigDecimal version) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_ARCHIVALTABLE_SUMMARY WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
			new Object[]{reportDate, version}, new M_CA3ArchivalSummaryRowMapper());
	}

	public List<M_CA3_Archival_Detail_Entity> getArchivalDetailByDateAndVersion(Date reportDate, BigDecimal version) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_ARCHIVALTABLE_DETAIL WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
			new Object[]{reportDate, version}, new M_CA3ArchivalDetailRowMapper());
	}

	public List<M_CA3_Resub_Summary_Entity> getResubSummaryByDateAndVersion(Date reportDate, BigDecimal version) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_RESUB_SUMMARYTABLE WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
			new Object[]{reportDate, version}, new M_CA3ResubSummaryRowMapper());
	}

	public List<M_CA3_Resub_Detail_Entity> getResubDetailByDateAndVersion(Date reportDate, BigDecimal version) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_RESUB_DETAILTABLE WHERE REPORT_DATE = ? AND REPORT_VERSION = ?",
			new Object[]{reportDate, version}, new M_CA3ResubDetailRowMapper());
	}

	// Base (not yet resubmitted) rows of a reporting date: REPORT_VERSION is NULL
	public List<M_CA3_Resub_Summary_Entity> getResubSummaryBaseByDate(Date reportDate) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_RESUB_SUMMARYTABLE WHERE REPORT_DATE = ? AND REPORT_VERSION IS NULL",
			new Object[]{reportDate}, new M_CA3ResubSummaryRowMapper());
	}

	public List<M_CA3_Resub_Detail_Entity> getResubDetailBaseByDate(Date reportDate) {
		return jdbcTemplate.query(
			"SELECT * FROM BRRS_M_CA3_RESUB_DETAILTABLE WHERE REPORT_DATE = ? AND REPORT_VERSION IS NULL",
			new Object[]{reportDate}, new M_CA3ResubDetailRowMapper());
	}

	public BigDecimal findMaxResubVersion(Date reportDate) {
		return jdbcTemplate.queryForObject(
			"SELECT MAX(REPORT_VERSION) FROM BRRS_M_CA3_RESUB_SUMMARYTABLE WHERE REPORT_DATE = ?",
			new Object[]{reportDate}, BigDecimal.class);
	}

	// Single rule used by the screen (Modify button) AND by the backend guard (updateResubReport):
	// a version is the highest one of its REPORT_DATE when it equals MAX(REPORT_VERSION) of that date.
	// maxVersion == null -> date not resubmitted yet: only the base row (version NULL) counts as latest.
	// compareTo (not equals) on purpose: BigDecimal.equals treats 1 and 1.0 as different values.
	private static boolean isHighestVersion(BigDecimal maxVersion, BigDecimal version) {
		if (maxVersion == null) {
			return version == null;
		}
		return version != null && version.compareTo(maxVersion) == 0;
	}

	// True when 'version' is the highest REPORT_VERSION of 'reportDate' (each REPORT_DATE is evaluated independently)
	public boolean isLatestResubVersion(Date reportDate, BigDecimal version) {
		return isHighestVersion(findMaxResubVersion(reportDate), version);
	}

	// =========================================================
	// JDBC WRITE METHODS
	// =========================================================

	private static final String R_FIELDS_SET =
		"R10_PRODUCT=?, R10_AMOUNT=?, R11_PRODUCT=?, R11_AMOUNT=?, R12_PRODUCT=?, R12_AMOUNT=?," +
		"R13_PRODUCT=?, R13_AMOUNT=?, R14_PRODUCT=?, R14_AMOUNT=?, R15_PRODUCT=?, R15_AMOUNT=?," +
		"R16_PRODUCT=?, R16_AMOUNT=?, R17_PRODUCT=?, R17_AMOUNT=?, R18_PRODUCT=?, R18_AMOUNT=?," +
		"R19_PRODUCT=?, R19_AMOUNT=?, R20_PRODUCT=?, R20_AMOUNT=?," +
		"R24_PRODUCT=?, R24_AMOUNT=?, R25_PRODUCT=?, R25_AMOUNT=?, R26_PRODUCT=?, R26_AMOUNT=?," +
		"R27_PRODUCT=?, R27_AMOUNT=?, R28_PRODUCT=?, R28_AMOUNT=?, R29_PRODUCT=?, R29_AMOUNT=?," +
		"R36_PRODUCT=?, R36_AMOUNT=?, R37_PRODUCT=?, R37_AMOUNT=?, R38_PRODUCT=?, R38_AMOUNT=?," +
		"R39_PRODUCT=?, R39_AMOUNT=?, R40_PRODUCT=?, R40_AMOUNT=?, R41_PRODUCT=?, R41_AMOUNT=?," +
		"R44_PRODUCT=?, R44_AMOUNT=?, R45_PRODUCT=?, R45_AMOUNT=?, R46_PRODUCT=?, R46_AMOUNT=?," +
		"R50_PRODUCT=?, R50_AMOUNT=?, R51_PRODUCT=?, R51_AMOUNT=?, R52_PRODUCT=?, R52_AMOUNT=?," +
		"R53_PRODUCT=?, R53_AMOUNT=?, R54_PRODUCT=?, R54_AMOUNT=?, R55_PRODUCT=?, R55_AMOUNT=?," +
		"R58_PRODUCT=?, R58_AMOUNT=?, R59_PRODUCT=?, R59_AMOUNT=?, R60_PRODUCT=?, R60_AMOUNT=?";

	private static final String R_COLS =
		"R10_PRODUCT,R10_AMOUNT,R11_PRODUCT,R11_AMOUNT,R12_PRODUCT,R12_AMOUNT," +
		"R13_PRODUCT,R13_AMOUNT,R14_PRODUCT,R14_AMOUNT,R15_PRODUCT,R15_AMOUNT," +
		"R16_PRODUCT,R16_AMOUNT,R17_PRODUCT,R17_AMOUNT,R18_PRODUCT,R18_AMOUNT," +
		"R19_PRODUCT,R19_AMOUNT,R20_PRODUCT,R20_AMOUNT," +
		"R24_PRODUCT,R24_AMOUNT,R25_PRODUCT,R25_AMOUNT,R26_PRODUCT,R26_AMOUNT," +
		"R27_PRODUCT,R27_AMOUNT,R28_PRODUCT,R28_AMOUNT,R29_PRODUCT,R29_AMOUNT," +
		"R36_PRODUCT,R36_AMOUNT,R37_PRODUCT,R37_AMOUNT,R38_PRODUCT,R38_AMOUNT," +
		"R39_PRODUCT,R39_AMOUNT,R40_PRODUCT,R40_AMOUNT,R41_PRODUCT,R41_AMOUNT," +
		"R44_PRODUCT,R44_AMOUNT,R45_PRODUCT,R45_AMOUNT,R46_PRODUCT,R46_AMOUNT," +
		"R50_PRODUCT,R50_AMOUNT,R51_PRODUCT,R51_AMOUNT,R52_PRODUCT,R52_AMOUNT," +
		"R53_PRODUCT,R53_AMOUNT,R54_PRODUCT,R54_AMOUNT,R55_PRODUCT,R55_AMOUNT," +
		"R58_PRODUCT,R58_AMOUNT,R59_PRODUCT,R59_AMOUNT,R60_PRODUCT,R60_AMOUNT";

	private static final String R_PLACEHOLDERS =
		"?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?," +   // R10-R20 = 22
		"?,?,?,?,?,?,?,?,?,?,?,?," +                         // R24-R29 = 12
		"?,?,?,?,?,?,?,?,?,?,?,?," +                         // R36-R41 = 12
		"?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?";   // R44-R46, R50-R55, R58-R60 = 24

	private Object[] rFieldValues(M_CA3_Summary_Entity e) {
		return new Object[]{
			e.getR10_PRODUCT(), e.getR10_AMOUNT(), e.getR11_PRODUCT(), e.getR11_AMOUNT(),
			e.getR12_PRODUCT(), e.getR12_AMOUNT(), e.getR13_PRODUCT(), e.getR13_AMOUNT(),
			e.getR14_PRODUCT(), e.getR14_AMOUNT(), e.getR15_PRODUCT(), e.getR15_AMOUNT(),
			e.getR16_PRODUCT(), e.getR16_AMOUNT(), e.getR17_PRODUCT(), e.getR17_AMOUNT(),
			e.getR18_PRODUCT(), e.getR18_AMOUNT(), e.getR19_PRODUCT(), e.getR19_AMOUNT(),
			e.getR20_PRODUCT(), e.getR20_AMOUNT(),
			e.getR24_PRODUCT(), e.getR24_AMOUNT(), e.getR25_PRODUCT(), e.getR25_AMOUNT(),
			e.getR26_PRODUCT(), e.getR26_AMOUNT(), e.getR27_PRODUCT(), e.getR27_AMOUNT(),
			e.getR28_PRODUCT(), e.getR28_AMOUNT(), e.getR29_PRODUCT(), e.getR29_AMOUNT(),
			e.getR36_PRODUCT(), e.getR36_AMOUNT(), e.getR37_PRODUCT(), e.getR37_AMOUNT(),
			e.getR38_PRODUCT(), e.getR38_AMOUNT(), e.getR39_PRODUCT(), e.getR39_AMOUNT(),
			e.getR40_PRODUCT(), e.getR40_AMOUNT(), e.getR41_PRODUCT(), e.getR41_AMOUNT(),
			e.getR44_PRODUCT(), e.getR44_AMOUNT(), e.getR45_PRODUCT(), e.getR45_AMOUNT(),
			e.getR46_PRODUCT(), e.getR46_AMOUNT(),
			e.getR50_PRODUCT(), e.getR50_AMOUNT(), e.getR51_PRODUCT(), e.getR51_AMOUNT(),
			e.getR52_PRODUCT(), e.getR52_AMOUNT(), e.getR53_PRODUCT(), e.getR53_AMOUNT(),
			e.getR54_PRODUCT(), e.getR54_AMOUNT(), e.getR55_PRODUCT(), e.getR55_AMOUNT(),
			e.getR58_PRODUCT(), e.getR58_AMOUNT(), e.getR59_PRODUCT(), e.getR59_AMOUNT(),
			e.getR60_PRODUCT(), e.getR60_AMOUNT()
		};
	}

	private Object[] rFieldValues(M_CA3_Detail_Entity e) {
		return new Object[]{
			e.getR10_PRODUCT(), e.getR10_AMOUNT(), e.getR11_PRODUCT(), e.getR11_AMOUNT(),
			e.getR12_PRODUCT(), e.getR12_AMOUNT(), e.getR13_PRODUCT(), e.getR13_AMOUNT(),
			e.getR14_PRODUCT(), e.getR14_AMOUNT(), e.getR15_PRODUCT(), e.getR15_AMOUNT(),
			e.getR16_PRODUCT(), e.getR16_AMOUNT(), e.getR17_PRODUCT(), e.getR17_AMOUNT(),
			e.getR18_PRODUCT(), e.getR18_AMOUNT(), e.getR19_PRODUCT(), e.getR19_AMOUNT(),
			e.getR20_PRODUCT(), e.getR20_AMOUNT(),
			e.getR24_PRODUCT(), e.getR24_AMOUNT(), e.getR25_PRODUCT(), e.getR25_AMOUNT(),
			e.getR26_PRODUCT(), e.getR26_AMOUNT(), e.getR27_PRODUCT(), e.getR27_AMOUNT(),
			e.getR28_PRODUCT(), e.getR28_AMOUNT(), e.getR29_PRODUCT(), e.getR29_AMOUNT(),
			e.getR36_PRODUCT(), e.getR36_AMOUNT(), e.getR37_PRODUCT(), e.getR37_AMOUNT(),
			e.getR38_PRODUCT(), e.getR38_AMOUNT(), e.getR39_PRODUCT(), e.getR39_AMOUNT(),
			e.getR40_PRODUCT(), e.getR40_AMOUNT(), e.getR41_PRODUCT(), e.getR41_AMOUNT(),
			e.getR44_PRODUCT(), e.getR44_AMOUNT(), e.getR45_PRODUCT(), e.getR45_AMOUNT(),
			e.getR46_PRODUCT(), e.getR46_AMOUNT(),
			e.getR50_PRODUCT(), e.getR50_AMOUNT(), e.getR51_PRODUCT(), e.getR51_AMOUNT(),
			e.getR52_PRODUCT(), e.getR52_AMOUNT(), e.getR53_PRODUCT(), e.getR53_AMOUNT(),
			e.getR54_PRODUCT(), e.getR54_AMOUNT(), e.getR55_PRODUCT(), e.getR55_AMOUNT(),
			e.getR58_PRODUCT(), e.getR58_AMOUNT(), e.getR59_PRODUCT(), e.getR59_AMOUNT(),
			e.getR60_PRODUCT(), e.getR60_AMOUNT()
		};
	}

	private Object[] rFieldValues(M_CA3_Archival_Summary_Entity e) {
		return new Object[]{
			e.getR10_PRODUCT(), e.getR10_AMOUNT(), e.getR11_PRODUCT(), e.getR11_AMOUNT(),
			e.getR12_PRODUCT(), e.getR12_AMOUNT(), e.getR13_PRODUCT(), e.getR13_AMOUNT(),
			e.getR14_PRODUCT(), e.getR14_AMOUNT(), e.getR15_PRODUCT(), e.getR15_AMOUNT(),
			e.getR16_PRODUCT(), e.getR16_AMOUNT(), e.getR17_PRODUCT(), e.getR17_AMOUNT(),
			e.getR18_PRODUCT(), e.getR18_AMOUNT(), e.getR19_PRODUCT(), e.getR19_AMOUNT(),
			e.getR20_PRODUCT(), e.getR20_AMOUNT(),
			e.getR24_PRODUCT(), e.getR24_AMOUNT(), e.getR25_PRODUCT(), e.getR25_AMOUNT(),
			e.getR26_PRODUCT(), e.getR26_AMOUNT(), e.getR27_PRODUCT(), e.getR27_AMOUNT(),
			e.getR28_PRODUCT(), e.getR28_AMOUNT(), e.getR29_PRODUCT(), e.getR29_AMOUNT(),
			e.getR36_PRODUCT(), e.getR36_AMOUNT(), e.getR37_PRODUCT(), e.getR37_AMOUNT(),
			e.getR38_PRODUCT(), e.getR38_AMOUNT(), e.getR39_PRODUCT(), e.getR39_AMOUNT(),
			e.getR40_PRODUCT(), e.getR40_AMOUNT(), e.getR41_PRODUCT(), e.getR41_AMOUNT(),
			e.getR44_PRODUCT(), e.getR44_AMOUNT(), e.getR45_PRODUCT(), e.getR45_AMOUNT(),
			e.getR46_PRODUCT(), e.getR46_AMOUNT(),
			e.getR50_PRODUCT(), e.getR50_AMOUNT(), e.getR51_PRODUCT(), e.getR51_AMOUNT(),
			e.getR52_PRODUCT(), e.getR52_AMOUNT(), e.getR53_PRODUCT(), e.getR53_AMOUNT(),
			e.getR54_PRODUCT(), e.getR54_AMOUNT(), e.getR55_PRODUCT(), e.getR55_AMOUNT(),
			e.getR58_PRODUCT(), e.getR58_AMOUNT(), e.getR59_PRODUCT(), e.getR59_AMOUNT(),
			e.getR60_PRODUCT(), e.getR60_AMOUNT()
		};
	}

	private Object[] rFieldValues(M_CA3_Archival_Detail_Entity e) {
		return new Object[]{
			e.getR10_PRODUCT(), e.getR10_AMOUNT(), e.getR11_PRODUCT(), e.getR11_AMOUNT(),
			e.getR12_PRODUCT(), e.getR12_AMOUNT(), e.getR13_PRODUCT(), e.getR13_AMOUNT(),
			e.getR14_PRODUCT(), e.getR14_AMOUNT(), e.getR15_PRODUCT(), e.getR15_AMOUNT(),
			e.getR16_PRODUCT(), e.getR16_AMOUNT(), e.getR17_PRODUCT(), e.getR17_AMOUNT(),
			e.getR18_PRODUCT(), e.getR18_AMOUNT(), e.getR19_PRODUCT(), e.getR19_AMOUNT(),
			e.getR20_PRODUCT(), e.getR20_AMOUNT(),
			e.getR24_PRODUCT(), e.getR24_AMOUNT(), e.getR25_PRODUCT(), e.getR25_AMOUNT(),
			e.getR26_PRODUCT(), e.getR26_AMOUNT(), e.getR27_PRODUCT(), e.getR27_AMOUNT(),
			e.getR28_PRODUCT(), e.getR28_AMOUNT(), e.getR29_PRODUCT(), e.getR29_AMOUNT(),
			e.getR36_PRODUCT(), e.getR36_AMOUNT(), e.getR37_PRODUCT(), e.getR37_AMOUNT(),
			e.getR38_PRODUCT(), e.getR38_AMOUNT(), e.getR39_PRODUCT(), e.getR39_AMOUNT(),
			e.getR40_PRODUCT(), e.getR40_AMOUNT(), e.getR41_PRODUCT(), e.getR41_AMOUNT(),
			e.getR44_PRODUCT(), e.getR44_AMOUNT(), e.getR45_PRODUCT(), e.getR45_AMOUNT(),
			e.getR46_PRODUCT(), e.getR46_AMOUNT(),
			e.getR50_PRODUCT(), e.getR50_AMOUNT(), e.getR51_PRODUCT(), e.getR51_AMOUNT(),
			e.getR52_PRODUCT(), e.getR52_AMOUNT(), e.getR53_PRODUCT(), e.getR53_AMOUNT(),
			e.getR54_PRODUCT(), e.getR54_AMOUNT(), e.getR55_PRODUCT(), e.getR55_AMOUNT(),
			e.getR58_PRODUCT(), e.getR58_AMOUNT(), e.getR59_PRODUCT(), e.getR59_AMOUNT(),
			e.getR60_PRODUCT(), e.getR60_AMOUNT()
		};
	}

	private Object[] rFieldValues(M_CA3_Resub_Summary_Entity e) {
		return new Object[]{
			e.getR10_PRODUCT(), e.getR10_AMOUNT(), e.getR11_PRODUCT(), e.getR11_AMOUNT(),
			e.getR12_PRODUCT(), e.getR12_AMOUNT(), e.getR13_PRODUCT(), e.getR13_AMOUNT(),
			e.getR14_PRODUCT(), e.getR14_AMOUNT(), e.getR15_PRODUCT(), e.getR15_AMOUNT(),
			e.getR16_PRODUCT(), e.getR16_AMOUNT(), e.getR17_PRODUCT(), e.getR17_AMOUNT(),
			e.getR18_PRODUCT(), e.getR18_AMOUNT(), e.getR19_PRODUCT(), e.getR19_AMOUNT(),
			e.getR20_PRODUCT(), e.getR20_AMOUNT(),
			e.getR24_PRODUCT(), e.getR24_AMOUNT(), e.getR25_PRODUCT(), e.getR25_AMOUNT(),
			e.getR26_PRODUCT(), e.getR26_AMOUNT(), e.getR27_PRODUCT(), e.getR27_AMOUNT(),
			e.getR28_PRODUCT(), e.getR28_AMOUNT(), e.getR29_PRODUCT(), e.getR29_AMOUNT(),
			e.getR36_PRODUCT(), e.getR36_AMOUNT(), e.getR37_PRODUCT(), e.getR37_AMOUNT(),
			e.getR38_PRODUCT(), e.getR38_AMOUNT(), e.getR39_PRODUCT(), e.getR39_AMOUNT(),
			e.getR40_PRODUCT(), e.getR40_AMOUNT(), e.getR41_PRODUCT(), e.getR41_AMOUNT(),
			e.getR44_PRODUCT(), e.getR44_AMOUNT(), e.getR45_PRODUCT(), e.getR45_AMOUNT(),
			e.getR46_PRODUCT(), e.getR46_AMOUNT(),
			e.getR50_PRODUCT(), e.getR50_AMOUNT(), e.getR51_PRODUCT(), e.getR51_AMOUNT(),
			e.getR52_PRODUCT(), e.getR52_AMOUNT(), e.getR53_PRODUCT(), e.getR53_AMOUNT(),
			e.getR54_PRODUCT(), e.getR54_AMOUNT(), e.getR55_PRODUCT(), e.getR55_AMOUNT(),
			e.getR58_PRODUCT(), e.getR58_AMOUNT(), e.getR59_PRODUCT(), e.getR59_AMOUNT(),
			e.getR60_PRODUCT(), e.getR60_AMOUNT()
		};
	}

	private Object[] rFieldValues(M_CA3_Resub_Detail_Entity e) {
		return new Object[]{
			e.getR10_PRODUCT(), e.getR10_AMOUNT(), e.getR11_PRODUCT(), e.getR11_AMOUNT(),
			e.getR12_PRODUCT(), e.getR12_AMOUNT(), e.getR13_PRODUCT(), e.getR13_AMOUNT(),
			e.getR14_PRODUCT(), e.getR14_AMOUNT(), e.getR15_PRODUCT(), e.getR15_AMOUNT(),
			e.getR16_PRODUCT(), e.getR16_AMOUNT(), e.getR17_PRODUCT(), e.getR17_AMOUNT(),
			e.getR18_PRODUCT(), e.getR18_AMOUNT(), e.getR19_PRODUCT(), e.getR19_AMOUNT(),
			e.getR20_PRODUCT(), e.getR20_AMOUNT(),
			e.getR24_PRODUCT(), e.getR24_AMOUNT(), e.getR25_PRODUCT(), e.getR25_AMOUNT(),
			e.getR26_PRODUCT(), e.getR26_AMOUNT(), e.getR27_PRODUCT(), e.getR27_AMOUNT(),
			e.getR28_PRODUCT(), e.getR28_AMOUNT(), e.getR29_PRODUCT(), e.getR29_AMOUNT(),
			e.getR36_PRODUCT(), e.getR36_AMOUNT(), e.getR37_PRODUCT(), e.getR37_AMOUNT(),
			e.getR38_PRODUCT(), e.getR38_AMOUNT(), e.getR39_PRODUCT(), e.getR39_AMOUNT(),
			e.getR40_PRODUCT(), e.getR40_AMOUNT(), e.getR41_PRODUCT(), e.getR41_AMOUNT(),
			e.getR44_PRODUCT(), e.getR44_AMOUNT(), e.getR45_PRODUCT(), e.getR45_AMOUNT(),
			e.getR46_PRODUCT(), e.getR46_AMOUNT(),
			e.getR50_PRODUCT(), e.getR50_AMOUNT(), e.getR51_PRODUCT(), e.getR51_AMOUNT(),
			e.getR52_PRODUCT(), e.getR52_AMOUNT(), e.getR53_PRODUCT(), e.getR53_AMOUNT(),
			e.getR54_PRODUCT(), e.getR54_AMOUNT(), e.getR55_PRODUCT(), e.getR55_AMOUNT(),
			e.getR58_PRODUCT(), e.getR58_AMOUNT(), e.getR59_PRODUCT(), e.getR59_AMOUNT(),
			e.getR60_PRODUCT(), e.getR60_AMOUNT()
		};
	}

	private void saveSummary(M_CA3_Summary_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 8];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length]     = e.getREPORT_VERSION();
		params[rVals.length + 1] = e.getREPORT_FREQUENCY();
		params[rVals.length + 2] = e.getREPORT_CODE();
		params[rVals.length + 3] = e.getREPORT_DESC();
		params[rVals.length + 4] = e.getENTITY_FLG();
		params[rVals.length + 5] = e.getMODIFY_FLG();
		params[rVals.length + 6] = e.getDEL_FLG();
		params[rVals.length + 7] = e.getREPORT_DATE();
		jdbcTemplate.update(
			"UPDATE BRRS_M_CA3_SUMMARYTABLE SET " + R_FIELDS_SET +
			",REPORT_VERSION=?,REPORT_FREQUENCY=?,REPORT_CODE=?,REPORT_DESC=?,ENTITY_FLG=?,MODIFY_FLG=?,DEL_FLG=?" +
			" WHERE REPORT_DATE=?", params);
	}

	private void saveDetail(M_CA3_Detail_Entity e) {
		int cnt = jdbcTemplate.queryForObject(
			"SELECT COUNT(*) FROM BRRS_M_CA3_DETAILTABLE WHERE REPORT_DATE=?",
			new Object[]{e.getREPORT_DATE()}, Integer.class);
		Object[] rVals = rFieldValues(e);
		if (cnt > 0) {
			Object[] params = new Object[rVals.length + 8];
			System.arraycopy(rVals, 0, params, 0, rVals.length);
			params[rVals.length]     = e.getREPORT_VERSION();
			params[rVals.length + 1] = e.getREPORT_FREQUENCY();
			params[rVals.length + 2] = e.getREPORT_CODE();
			params[rVals.length + 3] = e.getREPORT_DESC();
			params[rVals.length + 4] = e.getENTITY_FLG();
			params[rVals.length + 5] = e.getMODIFY_FLG();
			params[rVals.length + 6] = e.getDEL_FLG();
			params[rVals.length + 7] = e.getREPORT_DATE();
			jdbcTemplate.update(
				"UPDATE BRRS_M_CA3_DETAILTABLE SET " + R_FIELDS_SET +
				",REPORT_VERSION=?,REPORT_FREQUENCY=?,REPORT_CODE=?,REPORT_DESC=?,ENTITY_FLG=?,MODIFY_FLG=?,DEL_FLG=?" +
				" WHERE REPORT_DATE=?", params);
		} else {
			Object[] params = new Object[rVals.length + 8];
			System.arraycopy(rVals, 0, params, 0, rVals.length);
			params[rVals.length]     = e.getREPORT_DATE();
			params[rVals.length + 1] = e.getREPORT_VERSION();
			params[rVals.length + 2] = e.getREPORT_FREQUENCY();
			params[rVals.length + 3] = e.getREPORT_CODE();
			params[rVals.length + 4] = e.getREPORT_DESC();
			params[rVals.length + 5] = e.getENTITY_FLG();
			params[rVals.length + 6] = e.getMODIFY_FLG();
			params[rVals.length + 7] = e.getDEL_FLG();
			jdbcTemplate.update(
				"INSERT INTO BRRS_M_CA3_DETAILTABLE (REPORT_DATE," + R_COLS +
				",REPORT_VERSION,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC,ENTITY_FLG,MODIFY_FLG,DEL_FLG) VALUES (?," +
				R_PLACEHOLDERS + ",?,?,?,?,?,?,?)", params);
		}
	}

	private void insertResubSummary(M_CA3_Resub_Summary_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 6];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length]     = e.getReportDate();
		params[rVals.length + 1] = e.getReportVersion();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		jdbcTemplate.update(
			"INSERT INTO BRRS_M_CA3_RESUB_SUMMARYTABLE (" + R_COLS +
			",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC) VALUES (" +
			R_PLACEHOLDERS + ",?,?,?,?,?,?)", params);
	}

	private void insertResubDetail(M_CA3_Resub_Detail_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 6];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length]     = e.getReportDate();
		params[rVals.length + 1] = e.getReportVersion();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		jdbcTemplate.update(
			"INSERT INTO BRRS_M_CA3_RESUB_DETAILTABLE (" + R_COLS +
			",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC) VALUES (" +
			R_PLACEHOLDERS + ",?,?,?,?,?,?)", params);
	}

	private void insertArchivalSummary(M_CA3_Archival_Summary_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 6];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length]     = e.getReportDate();
		params[rVals.length + 1] = e.getReportVersion();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		jdbcTemplate.update(
			"INSERT INTO BRRS_M_CA3_ARCHIVALTABLE_SUMMARY (" + R_COLS +
			",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC) VALUES (" +
			R_PLACEHOLDERS + ",?,?,?,?,?,?)", params);
	}

	private void insertArchivalDetail(M_CA3_Archival_Detail_Entity e) {
		Object[] rVals = rFieldValues(e);
		Object[] params = new Object[rVals.length + 6];
		System.arraycopy(rVals, 0, params, 0, rVals.length);
		params[rVals.length]     = e.getReportDate();
		params[rVals.length + 1] = e.getReportVersion();
		params[rVals.length + 2] = e.getReportResubDate();
		params[rVals.length + 3] = e.getReport_frequency();
		params[rVals.length + 4] = e.getReport_code();
		params[rVals.length + 5] = e.getReport_desc();
		jdbcTemplate.update(
			"INSERT INTO BRRS_M_CA3_ARCHIVALTABLE_DETAIL (" + R_COLS +
			",REPORT_DATE,REPORT_VERSION,REPORT_RESUBDATE,REPORT_FREQUENCY,REPORT_CODE,REPORT_DESC) VALUES (" +
			R_PLACEHOLDERS + ",?,?,?,?,?,?)", params);
	}

	public ModelAndView getBRRS_M_CA3View(String reportId, String fromdate, String todate, String currency,
			String dtltype, Pageable pageable, String type, BigDecimal version,HttpServletRequest req1,Model md) {

		ModelAndView mv = new ModelAndView();
		
		String userid = (String) req1.getSession().getAttribute("USERID");

		System.out.println("User Id Maker and Checker: " + userid);
		String role = userProfileRep.getUserRole(userid);
		md.addAttribute("role", role);
		System.out.println("Role: " + role);
		
		int pageSize = pageable.getPageSize();
		int currentPage = pageable.getPageNumber();
		int startItem = currentPage * pageSize;
		System.out.println("dtltype...." + dtltype);
		System.out.println("type...." + type);

		try {

			// Parse only once
			Date d1 = dateformat.parse(todate);

			// Modify button gate: in RESUB mode the screen is modifiable only for the highest REPORT_VERSION
			// of this REPORT_DATE. NORMAL / ARCHIVAL views are not version-gated here -> true (behaviour unchanged).
			boolean isLatestVersion = !"RESUB".equalsIgnoreCase(type) || isLatestResubVersion(d1, version);
			mv.addObject("isLatestVersion", isLatestVersion);

			System.out.println("======= VIEW SCREEN =======");
			System.out.println("TYPE      : " + type);
			System.out.println("DTLTYPE   : " + dtltype);
			System.out.println("DATE      : " + d1);
			System.out.println("VERSION   : " + version);
			System.out.println("==========================");

			// ===========================================================
			// SUMMARY SECTION
			// ===========================================================

			// ---------- CASE 1: ARCHIVAL ----------
			if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {
				List<M_CA3_Archival_Summary_Entity> T1Master = getArchivalSummaryByDateAndVersion(d1, version);
				mv.addObject("displaymode", "summary");

				mv.addObject("reportsummary", T1Master);
			}

			// ---------- CASE 2: RESUB ----------
			else if ("RESUB".equalsIgnoreCase(type) && version != null) {
				List<M_CA3_Resub_Summary_Entity> T1Master = getResubSummaryByDateAndVersion(d1, version);

				mv.addObject("displaymode", "resubSummary");
				mv.addObject("reportsummary", T1Master);
			}

			// ---------- CASE 2B: RESUB, reporting date not resubmitted yet (version NULL) ----------
			else if ("RESUB".equalsIgnoreCase(type)) {
				List<M_CA3_Summary_Entity> liveData = getSummaryByDate(d1);
				if (liveData != null && !liveData.isEmpty()) {
					mv.addObject("displaymode", "summary");
					mv.addObject("reportsummary", liveData);
				} else {
					List<M_CA3_Resub_Summary_Entity> baseData = getResubSummaryBaseByDate(d1);
					System.out.println("Resub base summary size : " + baseData.size());
					mv.addObject("displaymode", "resubSummary");
					mv.addObject("reportsummary", baseData);
				}
			}

			// ---------- CASE 3: NORMAL ----------
			else {
				List<M_CA3_Summary_Entity> T1Master = getSummaryByDate(dateformat.parse(todate));
				System.out.println("T1Master Size " + T1Master.size());
				mv.addObject("displaymode", "summary");
				mv.addObject("reportsummary", T1Master);
			}

			// ---------- CASE 4: DETAIL (NEW, ONLY ADDITION) ----------
			if ("detail".equalsIgnoreCase(dtltype)) {

				// DETAIL + ARCHIVAL
				if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {

					List<M_CA3_Archival_Detail_Entity> T1Master = getArchivalDetailByDateAndVersion(d1, version);
					mv.addObject("displaymode", "Details");
					mv.addObject("reportsummary", T1Master);
				}
				// ---------- RESUB DETAIL ----------
				else if ("RESUB".equalsIgnoreCase(type) && version != null) {

					List<M_CA3_Resub_Detail_Entity> T1Master = getResubDetailByDateAndVersion(d1, version);

					System.out.println("Resub Detail Size : " + T1Master.size());

					mv.addObject("displaymode", "resubDetail");
					mv.addObject("reportsummary", T1Master);
				}
				// ---------- RESUB DETAIL, date not resubmitted yet (version NULL) ----------
				else if ("RESUB".equalsIgnoreCase(type)) {

					List<M_CA3_Detail_Entity> liveDetail = getDetailByDate(d1);
					if (liveDetail != null && !liveDetail.isEmpty()) {
						mv.addObject("displaymode", "Details");
						mv.addObject("reportsummary", liveDetail);
					} else {
						List<M_CA3_Resub_Detail_Entity> baseDetail = getResubDetailBaseByDate(d1);
						System.out.println("Resub base detail size : " + baseDetail.size());
						mv.addObject("displaymode", "resubDetail");
						mv.addObject("reportsummary", baseDetail);
					}
				}
				// DETAIL + NORMAL
				else {

					List<M_CA3_Detail_Entity> T1Master = getDetailByDate(dateformat.parse(todate));
					System.out.println("Details......T1Master Size " + T1Master.size());
					mv.addObject("displaymode", "Details");
					mv.addObject("reportsummary", T1Master);
				}
			}

		} catch (ParseException e) {
			e.printStackTrace();
		}

		mv.setViewName("BRRS/M_CA3");
		System.out.println("View set to: " + mv.getViewName());
		return mv;
	}

	// =========================================================
	// NORMAL UPDATE WORKFLOW (Maker-Checker with MOD Table)
	// =========================================================

	public static final int[] CA3_MOD_R_ROWS = {
		10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20,
		24, 25, 26, 27, 28, 29,
		36, 37, 38, 39, 40, 41,
		44, 45, 46,
		50, 51, 52, 53, 54, 55,
		58, 59, 60
	};

	public static final String[] CA3_MOD_R_FIELDS = { "PRODUCT", "AMOUNT" };

	/** Fetch LIVE summary row for a given report date (baseline reference). */
	public M_CA3_Summary_Entity findByReportDate(Date reportDate) {
		String selectSql = "SELECT * FROM BRRS_M_CA3_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
		List<M_CA3_Summary_Entity> list = jdbcTemplate.query(selectSql,
				new Object[] { reportDate }, new M_CA3SummaryRowMapper());
		return list.isEmpty() ? null : list.get(0);
	}

	/** Fetch existing MOD row (pending maker edit), if any. */
	public M_CA3_Summary_Entity findModRecordByReportDate(Date reportDate) {
		String selectSql = "SELECT * FROM BRRS_M_CA3_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
		List<M_CA3_Summary_Entity> list = jdbcTemplate.query(selectSql,
				new Object[] { reportDate }, new M_CA3SummaryRowMapper());
		return list.isEmpty() ? null : list.get(0);
	}

	/** Normalizes a raw value: trims, converts String numeric to BigDecimal, or null. */
	private Object cleanValue(Object value, String field) {
		if (value == null) {
			return null;
		}
		if (value instanceof String) {
			String s = ((String) value).trim().replace(",", "");
			if (s.isEmpty()) {
				return null;
			}
			if ("AMOUNT".equalsIgnoreCase(field)) {
				try {
					return new java.math.BigDecimal(s);
				} catch (NumberFormatException nfe) {
					return null;
				}
			}
			return s;
		}
		return value;
	}

	/** Copies non-null values from updatedEntity into targetEntity for all configured rows/fields. */
	private void applyChangesToEntity(int[] rows, String[] fields, M_CA3_Summary_Entity updatedEntity,
			M_CA3_Summary_Entity targetEntity) {
		for (int row : rows) {
			String prefix = "R" + row + "_";
			for (String field : fields) {
				String getterName = "get" + prefix + field;
				String setterName = "set" + prefix + field;

				try {
					Method getter = M_CA3_Summary_Entity.class.getMethod(getterName);
					Object value = cleanValue(getter.invoke(updatedEntity), field);

					if (value == null) {
						continue;
					}

					Method setter = M_CA3_Summary_Entity.class.getMethod(setterName, getter.getReturnType());
					setter.invoke(targetEntity, value);

				} catch (NoSuchMethodException e) {
					// Skip gracefully if method doesn't exist
				} catch (Exception e) {
					throw new RuntimeException("Error applying field: " + getterName, e);
				}
			}
		}
	}

	/** Saves or updates the entity in BRRS_M_CA3_MOD_SUMMARYTABLE only. */
	public void saveModSummaryEntity(M_CA3_Summary_Entity entity) {
		NamedParameterJdbcTemplate namedParamJdbc = new NamedParameterJdbcTemplate(jdbcTemplate);

		String checkSql = "SELECT COUNT(*) FROM BRRS_M_CA3_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(:reportDate)";
		MapSqlParameterSource checkParams = new MapSqlParameterSource("reportDate", entity.getREPORT_DATE());
		Integer count = namedParamJdbc.queryForObject(checkSql, checkParams, Integer.class);

		MapSqlParameterSource params = new MapSqlParameterSource()
				.addValue("reportDate", entity.getREPORT_DATE())
				.addValue("reportVersion", entity.getREPORT_VERSION())
				.addValue("reportFrequency", entity.getREPORT_FREQUENCY())
				.addValue("reportCode", entity.getREPORT_CODE())
				.addValue("reportDesc", entity.getREPORT_DESC())
				.addValue("entityFlg", entity.getENTITY_FLG())
				.addValue("modifyFlg", entity.getMODIFY_FLG())
				.addValue("delFlg", entity.getDEL_FLG());

		StringBuilder updateSetSql = new StringBuilder(
				"REPORT_VERSION = :reportVersion, "
				+ "REPORT_FREQUENCY = :reportFrequency, "
				+ "REPORT_CODE = :reportCode, "
				+ "REPORT_DESC = :reportDesc, "
				+ "ENTITY_FLG = :entityFlg, "
				+ "MODIFY_FLG = :modifyFlg, "
				+ "DEL_FLG = :delFlg");

		List<String> insertColumns = new ArrayList<>(Arrays.asList(
				"REPORT_DATE", "REPORT_VERSION", "REPORT_FREQUENCY",
				"REPORT_CODE", "REPORT_DESC", "ENTITY_FLG", "MODIFY_FLG", "DEL_FLG"));

		List<String> insertValues = new ArrayList<>(Arrays.asList(
				":reportDate", ":reportVersion", ":reportFrequency",
				":reportCode", ":reportDesc", ":entityFlg", ":modifyFlg", ":delFlg"));

		for (int row : CA3_MOD_R_ROWS) {
			String prefix = "R" + row + "_";
			for (String field : CA3_MOD_R_FIELDS) {
				String getterName = "get" + prefix + field;
				String paramName = "r" + row + "_" + field.toLowerCase();
				String columnName = prefix + field.toUpperCase();

				try {
					Method getter = M_CA3_Summary_Entity.class.getMethod(getterName);
					Object value = cleanValue(getter.invoke(entity), field);
					params.addValue(paramName, value);

					updateSetSql.append(", ").append(columnName).append(" = :").append(paramName);
					insertColumns.add(columnName);
					insertValues.add(":" + paramName);

				} catch (NoSuchMethodException e) {
					// Skip
				} catch (Exception e) {
					throw new RuntimeException("Error mapping column for MOD table: " + columnName, e);
				}
			}
		}

		if (count != null && count > 0) {
			String updateSql = "UPDATE BRRS_M_CA3_MOD_SUMMARYTABLE SET " + updateSetSql.toString()
					+ " WHERE TRUNC(REPORT_DATE) = TRUNC(:reportDate)";
			namedParamJdbc.update(updateSql, params);
			System.out.println("✔ BRRS_M_CA3_MOD_SUMMARYTABLE updated successfully.");
		} else {
			String insertSql = "INSERT INTO BRRS_M_CA3_MOD_SUMMARYTABLE (" + String.join(", ", insertColumns)
					+ ") VALUES (" + String.join(", ", insertValues) + ")";
			namedParamJdbc.update(insertSql, params);
			System.out.println("✔ BRRS_M_CA3_MOD_SUMMARYTABLE inserted successfully.");
		}
	}

	@Transactional
	public void updateReport(M_CA3_Summary_Entity updatedEntity) {
		System.out.println("Came to M_CA3 updateReport (MOD path)");
		System.out.println("Report Date: " + updatedEntity.getREPORT_DATE());

		// 1. Fetch live summary record as baseline reference
		M_CA3_Summary_Entity liveSummary = findByReportDate(updatedEntity.getREPORT_DATE());
		if (liveSummary == null) {
			throw new RuntimeException(
					"Record not found in live summary table for REPORT_DATE : " + updatedEntity.getREPORT_DATE());
		}

		// 2. Check if a mod record already exists. If not, copy from live summary baseline.
		M_CA3_Summary_Entity modRecord = findModRecordByReportDate(updatedEntity.getREPORT_DATE());
		if (modRecord == null) {
			modRecord = new M_CA3_Summary_Entity();
			BeanUtils.copyProperties(liveSummary, modRecord);
		}

		// 3. Keep old copy for audit comparison
		M_CA3_Summary_Entity oldcopy = new M_CA3_Summary_Entity();
		BeanUtils.copyProperties(modRecord, oldcopy);

		// 4. Apply updates ONLY to the modRecord object (Live tables remain untouched!)
		applyChangesToEntity(CA3_MOD_R_ROWS, CA3_MOD_R_FIELDS, updatedEntity, modRecord);

		// 5. Evaluate audit changes against the mod baseline
		String changes = auditService.getChanges(oldcopy, modRecord);
		System.out.println("M_CA3 Changes Length = " + (changes != null ? changes.length() : 0));

		// 6. Set Maker-Checker Flags
		modRecord.setENTITY_FLG("Y");
		modRecord.setMODIFY_FLG("Y");
		modRecord.setDEL_FLG("N");

		// 7. Save/Update into MOD Summary Table ONLY (Live tables remain intact)
		saveModSummaryEntity(modRecord);
		System.out.println("✔ Record saved into BRRS_M_CA3_MOD_SUMMARYTABLE for Checker Approval");

		// 8. Log Audit Trail if changes exist
		if (changes != null && !changes.isEmpty()) {
			auditService.compareEntitiesmanual(oldcopy, modRecord, updatedEntity.getREPORT_DATE().toString(),
					"M CA3 Summary Screen", "BRRS_M_CA3_MOD_SUMMARYTABLE");
		}
	}

	@Transactional
	public void approveReport(Date reportDate) {
		// 1. Fetch pending modification record from MOD table
		List<M_CA3_Summary_Entity> pending = jdbcTemplate.query(
				"SELECT * FROM BRRS_M_CA3_MOD_SUMMARYTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?) AND MODIFY_FLG = 'Y'",
				new Object[] { reportDate }, new M_CA3SummaryRowMapper());

		if (pending == null || pending.isEmpty()) {
			throw new RuntimeException("No pending modification found for approval on date: " + reportDate);
		}

		// 2. TRANSFER MOD VALUES TO LIVE SUMMARY AND DETAIL TABLES (Happens ONLY on approval)
		transferModValuesToLiveTables(pending.get(0), reportDate);

		// 3. Mark modified flag as 'N' (Approved) in the MOD table
		jdbcTemplate.update(
				"UPDATE BRRS_M_CA3_MOD_SUMMARYTABLE SET MODIFY_FLG = 'N' WHERE TRUNC(REPORT_DATE) = TRUNC(?)",
			reportDate);

		System.out.println(
				"✔ M_CA3 Checker Approved Successfully: MOD values successfully transferred to Summary & Detail live tables.");
	}

	private void transferModValuesToLiveTables(M_CA3_Summary_Entity modRecord, Date reportDate) {
		// Ensure detail record exists for this date
		Integer detailCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM BRRS_M_CA3_DETAILTABLE WHERE TRUNC(REPORT_DATE) = TRUNC(?)",
				new Object[] { reportDate }, Integer.class);
		if (detailCount == null || detailCount == 0) {
			jdbcTemplate.update(
					"INSERT INTO BRRS_M_CA3_DETAILTABLE (REPORT_DATE, ENTITY_FLG, MODIFY_FLG, DEL_FLG) VALUES (?, 'Y', 'N', 'N')",
					reportDate);
		}

		for (int row : CA3_MOD_R_ROWS) {
			String prefix = "R" + row + "_";
			for (String field : CA3_MOD_R_FIELDS) {
				String getterName = "get" + prefix + field;
				String columnName = prefix + field.toUpperCase();

				try {
					Method getter = M_CA3_Summary_Entity.class.getMethod(getterName);
					Object value = cleanValue(getter.invoke(modRecord), field);

					if (value == null) {
						continue;
					}

					// Update Live Summary Table
					String summarySql = "UPDATE BRRS_M_CA3_SUMMARYTABLE SET " + columnName
							+ " = ? WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
					jdbcTemplate.update(summarySql, value, reportDate);

					// Update Live Detail Table
					String detailSql = "UPDATE BRRS_M_CA3_DETAILTABLE SET " + columnName
							+ " = ? WHERE TRUNC(REPORT_DATE) = TRUNC(?)";
					jdbcTemplate.update(detailSql, value, reportDate);

				} catch (NoSuchMethodException e) {
					// Skip
				} catch (Exception e) {
					throw new RuntimeException("Error transferring column to live tables: " + columnName, e);
				}
			}
		}

		// Update flags on Live Summary & Detail tables
		jdbcTemplate.update(
				"UPDATE BRRS_M_CA3_SUMMARYTABLE SET ENTITY_FLG = 'Y', MODIFY_FLG = 'N', DEL_FLG = 'N' WHERE TRUNC(REPORT_DATE) = TRUNC(?)",
			reportDate);
		jdbcTemplate.update(
				"UPDATE BRRS_M_CA3_DETAILTABLE SET ENTITY_FLG = 'Y', MODIFY_FLG = 'N', DEL_FLG = 'N' WHERE TRUNC(REPORT_DATE) = TRUNC(?)",
			reportDate);
	}

	public void updateReport2(M_CA3_Summary_Entity updatedEntity) {
		// Consolidated into updateReport()
	}

	public void updateReport3(M_CA3_Summary_Entity updatedEntity) {
		// Consolidated into updateReport()
	}

	public void updateReport4(M_CA3_Summary_Entity updatedEntity) {
		// Consolidated into updateReport()
	}

	public void updateReport5(M_CA3_Summary_Entity updatedEntity) {
		// Consolidated into updateReport()
	}

	public void updateReport6(M_CA3_Summary_Entity updatedEntity) {
		// Consolidated into updateReport()
	}

	// Version the maker was looking at when pressing Submit: taken from the bound entity, otherwise from the
	// "reportVersion" request parameter posted by M_CA3.html. null = base row (date not resubmitted yet).
	private BigDecimal resolveRequestedResubVersion(M_CA3_Resub_Summary_Entity updatedEntity) {
		if (updatedEntity.getReportVersion() != null) {
			return updatedEntity.getReportVersion();
		}
		ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
		if (attrs != null) {
			String param = attrs.getRequest().getParameter("reportVersion");
			if (param != null && !param.trim().isEmpty()) {
				try {
					return new BigDecimal(param.trim());
				} catch (NumberFormatException e) {
					throw new RuntimeException("Invalid report version : " + param);
				}
			}
		}
		return null;
	}

	public void updateResubReport(M_CA3_Resub_Summary_Entity updatedEntity) {

		   System.out.println("Came toM_C Resub Service");
		Date reportDate = updatedEntity.getReportDate();

		BigDecimal maxResubVer = findMaxResubVersion(reportDate);

		// Version guard: only the highest REPORT_VERSION of this REPORT_DATE may be modified (resubmitted).
		// Rejects older versions (stale page / direct request) before anything is written.
		BigDecimal requestedVersion = resolveRequestedResubVersion(updatedEntity);
		if (!isHighestVersion(maxResubVer, requestedVersion)) {
			throw new RuntimeException("Only the latest version of this report date can be modified. Requested version: "
					+ (requestedVersion == null ? "none" : requestedVersion.toPlainString()) + ", latest version: "
					+ (maxResubVer == null ? "none (not resubmitted yet)" : maxResubVer.toPlainString()));
		}

		// First resubmission for this reporting date (only the base row with NULL version exists) -> start from version 1
		// if (maxResubVer == null) {
		// 	throw new RuntimeException("No record for report date: " + reportDate);
		// }
		if (maxResubVer == null) {
			maxResubVer = BigDecimal.ZERO;
		}

		BigDecimal newVersion = maxResubVer.add(BigDecimal.ONE);
		Date now = new Date();

		M_CA3_Resub_Summary_Entity resubSummary = new M_CA3_Resub_Summary_Entity();
		BeanUtils.copyProperties(updatedEntity, resubSummary, "reportDate", "reportVersion", "reportResubDate");
		resubSummary.setReportDate(reportDate);
		resubSummary.setReportVersion(newVersion);
		resubSummary.setReportResubDate(now);

		M_CA3_Resub_Detail_Entity resubDetail = new M_CA3_Resub_Detail_Entity();
		BeanUtils.copyProperties(updatedEntity, resubDetail, "reportDate", "reportVersion", "reportResubDate");
		resubDetail.setReportDate(reportDate);
		resubDetail.setReportVersion(newVersion);
		resubDetail.setReportResubDate(now);

		M_CA3_Archival_Summary_Entity archSummary = new M_CA3_Archival_Summary_Entity();
		BeanUtils.copyProperties(updatedEntity, archSummary, "reportDate", "reportVersion", "reportResubDate");
		archSummary.setReportDate(reportDate);
		archSummary.setReportVersion(newVersion);
		archSummary.setReportResubDate(now);

		M_CA3_Archival_Detail_Entity archDetail = new M_CA3_Archival_Detail_Entity();
		BeanUtils.copyProperties(updatedEntity, archDetail, "reportDate", "reportVersion", "reportResubDate");
		archDetail.setReportDate(reportDate);
		archDetail.setReportVersion(newVersion);
		archDetail.setReportResubDate(now);

		insertResubSummary(resubSummary);
		insertResubDetail(resubDetail);
		insertArchivalSummary(archSummary);
		insertArchivalDetail(archDetail);
	}

	public List<Object[]> get_M_CA3_archival() {

		String sql = "SELECT REPORT_DATE, REPORT_VERSION, REPORT_RESUBDATE "
				+ "FROM BRRS_M_CA3_ARCHIVALTABLE_SUMMARY "
				+ "WHERE REPORT_VERSION IS NOT NULL "
				+ "ORDER BY REPORT_DATE, REPORT_VERSION";

		return jdbcTemplate.query(sql,
				(rs, rowNum) -> new Object[] { rs.getDate("REPORT_DATE"),
						rs.getBigDecimal("REPORT_VERSION"), rs.getDate("REPORT_RESUBDATE") });
	}

	public List<Object[]> getM_CA3Resub() {
	    List<Object[]> resubList = new ArrayList<>();
	    try {
	        // Every version of every reporting date is listed (v1, v2, v3 ... as in the DB), so the older versions
	        // can be opened read-only (no Modify button) and only the highest one shows Modify on its screen.
	        // A date that was never resubmitted (only NULL-version base rows) is listed once with version NULL.
	        // The NULL base row of a date that already has versions is skipped (it is not a separate version).
	        String sql = "SELECT t.REPORT_DATE, t.REPORT_VERSION, MAX(t.REPORT_RESUBDATE) AS REPORT_RESUBDATE "
	                + "FROM BRRS_M_CA3_RESUB_SUMMARYTABLE t "
	                + "WHERE t.REPORT_VERSION IS NOT NULL "
	                + "OR NOT EXISTS (SELECT 1 FROM BRRS_M_CA3_RESUB_SUMMARYTABLE x "
	                + "WHERE x.REPORT_DATE = t.REPORT_DATE AND x.REPORT_VERSION IS NOT NULL) "
	                + "GROUP BY t.REPORT_DATE, t.REPORT_VERSION "
	                + "ORDER BY t.REPORT_DATE, t.REPORT_VERSION";

	        resubList = jdbcTemplate.query(sql,
	                (rs, rowNum) -> new Object[] { rs.getDate("REPORT_DATE"),
	                        rs.getBigDecimal("REPORT_VERSION"), rs.getDate("REPORT_RESUBDATE") });

	        if (resubList != null && !resubList.isEmpty()) {
	            System.out.println("Fetched " + resubList.size() + " record(s)");
	        } else {
	            System.out.println("No resubmission data found.");
	        }
	    } catch (Exception e) {
	        System.err.println("Error fetching M_CA3 Resub data: " + e.getMessage());
	        e.printStackTrace();
	    }
	    return resubList;
	}

	public List<Object[]> getM_CA3Archival() {
		List<Object[]> archivalList = new ArrayList<>();
		try {
			archivalList = get_M_CA3_archival();
			if (archivalList != null && !archivalList.isEmpty()) {
				System.out.println("Fetched " + archivalList.size() + " archival records");
			} else {
				System.out.println("No archival data found.");
			}
		} catch (Exception e) {
			System.err.println("Error fetching M_CA3 Archival data: " + e.getMessage());
			e.printStackTrace();
		}
		return archivalList;
	}

	// Normal format Excel

	public byte[] getBRRS_M_CA3Excel(String filename, String reportId, String fromdate, String todate, String currency,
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
				return getExcelM_CA3ARCHIVAL(filename, reportId, fromdate, todate, currency, dtltype, type, format,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else if ("RESUB".equalsIgnoreCase(type) && version != null) {
			logger.info("Service: Generating RESUB report for version {}", version);

			try {
				// ✅ Redirecting to Resub Excel
				return BRRS_M_CA3ResubExcel(filename, reportId, fromdate, todate, currency, dtltype, type, format,
						version);

			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else {

			if ("email".equalsIgnoreCase(format) && version == null) {
				logger.info("Got format as Email");
				logger.info("Service: Generating Email report for version {}", version);
				return BRRS_M_CA3EmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type, version);
			} else {

				// Fetch data

				List<M_CA3_Summary_Entity> dataList = getSummaryByDate(dateformat.parse(todate));

				if (dataList.isEmpty()) {
					logger.warn("Service: No data found for BRRS_M_CA3 report. Returning empty result.");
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
					// --- End of Style Definitions ---

					int startRow = 5;

					if (!dataList.isEmpty()) {
						for (int i = 0; i < dataList.size(); i++) {
							M_CA3_Summary_Entity record = dataList.get(i);
							System.out.println("rownumber=" + startRow + i);
							Row row = sheet.getRow(startRow + i);
							if (row == null) {
								row = sheet.createRow(startRow + i);
							}

							//REPORT_DATE
							row = sheet.getRow(5);
							Cell cell1 = row.getCell(1);
							if (cell1 == null) {
							    cell1 = row.createCell(1);
							}

							if (record.getREPORT_DATE() != null) {
							    cell1.setCellValue(record.getREPORT_DATE()); // java.util.Date
							    cell1.setCellStyle(dateStyle);
							} else {
							    cell1.setCellValue("");
							    cell1.setCellStyle(textStyle);
							}

							
							// row10
							// Column c
							row = sheet.getRow(9);

							Cell cell2 = row.createCell(2);
							if (record.getR10_AMOUNT() != null) {
								cell2.setCellValue(record.getR10_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row11
							row = sheet.getRow(10);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR11_AMOUNT() != null) {
								cell2.setCellValue(record.getR11_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row12
							row = sheet.getRow(11);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR12_AMOUNT() != null) {
								cell2.setCellValue(record.getR12_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row13
							row = sheet.getRow(12);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR13_AMOUNT() != null) {
								cell2.setCellValue(record.getR13_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row14
							row = sheet.getRow(13);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR14_AMOUNT() != null) {
								cell2.setCellValue(record.getR14_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row15
							row = sheet.getRow(14);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR15_AMOUNT() != null) {
								cell2.setCellValue(record.getR15_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row16
							row = sheet.getRow(15);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR16_AMOUNT() != null) {
								cell2.setCellValue(record.getR16_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row17
							row = sheet.getRow(16);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR17_AMOUNT() != null) {
								cell2.setCellValue(record.getR17_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row18
							row = sheet.getRow(17);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR18_AMOUNT() != null) {
								cell2.setCellValue(record.getR18_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row19
							row = sheet.getRow(18);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR19_AMOUNT() != null) {
								cell2.setCellValue(record.getR19_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row20
							row = sheet.getRow(19);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR20_AMOUNT() != null) {
								cell2.setCellValue(record.getR20_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");
							}

							// row24
							row = sheet.getRow(23);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR24_AMOUNT() != null) {
								cell2.setCellValue(record.getR24_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row25
							row = sheet.getRow(24);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR25_AMOUNT() != null) {
								cell2.setCellValue(record.getR25_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row26
							row = sheet.getRow(25);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR26_AMOUNT() != null) {
								cell2.setCellValue(record.getR26_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row27
							row = sheet.getRow(26);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR27_AMOUNT() != null) {
								cell2.setCellValue(record.getR27_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row28
							row = sheet.getRow(27);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR28_AMOUNT() != null) {
								cell2.setCellValue(record.getR28_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");
							}

							// row29
							row = sheet.getRow(28);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR29_AMOUNT() != null) {
								cell2.setCellValue(record.getR29_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");

							}

							// row36
							row = sheet.getRow(35);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR36_AMOUNT() != null) {
								cell2.setCellValue(record.getR36_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}
							// row37
							row = sheet.getRow(36);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR37_AMOUNT() != null) {
								cell2.setCellValue(record.getR37_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row38
							row = sheet.getRow(37);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR38_AMOUNT() != null) {
								cell2.setCellValue(record.getR38_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row39
							row = sheet.getRow(38);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR39_AMOUNT() != null) {
								cell2.setCellValue(record.getR39_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row40
							row = sheet.getRow(39);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR40_AMOUNT() != null) {
								cell2.setCellValue(record.getR40_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row41
							row = sheet.getRow(40);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR41_AMOUNT() != null) {
								cell2.setCellValue(record.getR41_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");

							}

							// row44
							row = sheet.getRow(43);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR44_AMOUNT() != null) {
								cell2.setCellValue(record.getR44_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row45
							row = sheet.getRow(44);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR45_AMOUNT() != null) {
								cell2.setCellValue(record.getR45_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");

							}

							// row46
							row = sheet.getRow(45);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR46_AMOUNT() != null) {
								cell2.setCellValue(record.getR46_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");

							}

							// row50
							row = sheet.getRow(49);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR50_AMOUNT() != null) {
								cell2.setCellValue(record.getR50_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row51
							row = sheet.getRow(50);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR51_AMOUNT() != null) {
								cell2.setCellValue(record.getR51_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row52
							row = sheet.getRow(51);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR52_AMOUNT() != null) {
								cell2.setCellValue(record.getR52_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row53
							row = sheet.getRow(52);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR53_AMOUNT() != null) {
								cell2.setCellValue(record.getR53_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row54
							row = sheet.getRow(53);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR54_AMOUNT() != null) {
								cell2.setCellValue(record.getR54_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row55
							row = sheet.getRow(54);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR55_AMOUNT() != null) {
								cell2.setCellValue(record.getR55_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");

							}

							// row58
							row = sheet.getRow(57);
							// Column b

							// Column c
							cell2 = row.createCell(2);
							if (record.getR58_AMOUNT() != null) {
								cell2.setCellValue(record.getR58_AMOUNT().doubleValue());
								cell2.setCellStyle(numberStyle);
							} else {
								cell2.setCellValue("");
								cell2.setCellStyle(textStyle);
							}

							// row59
							row = sheet.getRow(58);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR59_AMOUNT() != null) {
								cell2.setCellValue(record.getR59_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");

							}

							// row60
							row = sheet.getRow(14);
							// Column b

							// Column c
							cell2 = row.getCell(2);
							if (record.getR15_AMOUNT() != null) {
								cell2.setCellValue(record.getR15_AMOUNT().doubleValue());

							} else {
								cell2.setCellValue("");

							}
						}
						workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
					} else {

					}

					// Write the final workbook content to the in-memory stream.
					workbook.write(out);

					logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

					ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
					if (attrs != null) {
						HttpServletRequest request = attrs.getRequest();
						String userid = (String) request.getSession().getAttribute("USERID");
						auditService.createBusinessAudit(userid, "DOWNLOAD", "M_CA3 SUMMARY", null, "BRRS_M_CA3_SUMMARYTABLE");
					}
					return out.toByteArray();
				}
			}
		}
	}

	// Normal Email Excel
	public byte[] BRRS_M_CA3EmailExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Email Excel generation process in memory.");

		if ("ARCHIVAL".equalsIgnoreCase(type) && version != null) {
			try {
				// Redirecting to Archival
				return BRRS_M_CA3ArchivalEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else if ("RESUB".equalsIgnoreCase(type) && version != null) {
			logger.info("Service: Generating RESUB report for version {}", version);

			try {
				// ✅ Redirecting to Resub Excel
				return BRRS_M_CA3ResubEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);

			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		} else {
			List<M_CA3_Summary_Entity> dataList = getSummaryByDate(dateformat.parse(todate));

			if (dataList.isEmpty()) {
				logger.warn("Service: No data found for BRRS_M_CA3 report. Returning empty result.");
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
				// --- End of Style Definitions ---

				int startRow = 5;

				if (!dataList.isEmpty()) {
					for (int i = 0; i < dataList.size(); i++) {
						M_CA3_Summary_Entity record = dataList.get(i);
						System.out.println("rownumber=" + startRow + i);
						Row row = sheet.getRow(startRow + i);
						if (row == null) {
							row = sheet.createRow(startRow + i);
						}

						//REPORT_DATE
						row = sheet.getRow(5);
						Cell cell1 = row.getCell(1);
						if (cell1 == null) {
						    cell1 = row.createCell(1);
						}

						if (record.getREPORT_DATE() != null) {
						    cell1.setCellValue(record.getREPORT_DATE()); // java.util.Date
						    cell1.setCellStyle(dateStyle);
						} else {
						    cell1.setCellValue("");
						    cell1.setCellStyle(textStyle);
						}

						
						// row10
						// Column c
						row = sheet.getRow(9);
						Cell cell2 = row.createCell(2);
						if (record.getR10_AMOUNT() != null) {
							cell2.setCellValue(record.getR10_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row11
						row = sheet.getRow(10);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR11_AMOUNT() != null) {
							cell2.setCellValue(record.getR11_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row12
						row = sheet.getRow(11);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR12_AMOUNT() != null) {
							cell2.setCellValue(record.getR12_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row13
						row = sheet.getRow(12);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR13_AMOUNT() != null) {
							cell2.setCellValue(record.getR13_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row14
						row = sheet.getRow(13);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR14_AMOUNT() != null) {
							cell2.setCellValue(record.getR14_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row15
						row = sheet.getRow(14);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR15_AMOUNT() != null) {
							cell2.setCellValue(record.getR15_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row16
						row = sheet.getRow(15);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR16_AMOUNT() != null) {
							cell2.setCellValue(record.getR16_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row17
						row = sheet.getRow(16);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR17_AMOUNT() != null) {
							cell2.setCellValue(record.getR17_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row18
						row = sheet.getRow(17);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR18_AMOUNT() != null) {
							cell2.setCellValue(record.getR18_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row19
						row = sheet.getRow(18);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR19_AMOUNT() != null) {
							cell2.setCellValue(record.getR19_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row20
						row = sheet.getRow(19);
						// Column b

						// Column c
						cell2 = row.getCell(2);
						if (record.getR20_AMOUNT() != null) {
							cell2.setCellValue(record.getR20_AMOUNT().doubleValue());

						} else {
							cell2.setCellValue("");
						}

						// row24
						row = sheet.getRow(23);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR24_AMOUNT() != null) {
							cell2.setCellValue(record.getR24_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row25
						row = sheet.getRow(24);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR25_AMOUNT() != null) {
							cell2.setCellValue(record.getR25_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row26
						row = sheet.getRow(25);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR26_AMOUNT() != null) {
							cell2.setCellValue(record.getR26_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row27
						row = sheet.getRow(26);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR27_AMOUNT() != null) {
							cell2.setCellValue(record.getR27_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row28
						row = sheet.getRow(27);
						// Column b

						// Column c
						cell2 = row.getCell(2);
						if (record.getR28_AMOUNT() != null) {
							cell2.setCellValue(record.getR28_AMOUNT().doubleValue());

						} else {
							cell2.setCellValue("");
						}

						// row29
						row = sheet.getRow(28);
						// Column b

						// Column c
						cell2 = row.getCell(2);
						if (record.getR29_AMOUNT() != null) {
							cell2.setCellValue(record.getR29_AMOUNT().doubleValue());

						} else {
							cell2.setCellValue("");

						}
						
						
						// row36
						row = sheet.getRow(33);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR36_AMOUNT() != null) {
							cell2.setCellValue(record.getR36_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}
						// row37
						row = sheet.getRow(34);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR37_AMOUNT() != null) {
							cell2.setCellValue(record.getR37_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row38
						row = sheet.getRow(35);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR38_AMOUNT() != null) {
							cell2.setCellValue(record.getR38_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row39
						row = sheet.getRow(36);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR39_AMOUNT() != null) {
							cell2.setCellValue(record.getR39_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row40
						row = sheet.getRow(40);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR40_AMOUNT() != null) {
							cell2.setCellValue(record.getR40_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						/*
						 * // row41 row = sheet.getRow(38);
						 * 
						 * // Column b
						 * 
						 * // Column c cell2 = row.getCell(2); if (record.getR41_AMOUNT() != null) {
						 * cell2.setCellValue(record.getR41_AMOUNT().doubleValue());
						 * 
						 * } else { cell2.setCellValue("");
						 * 
						 * }
						 */

						// row44
						row = sheet.getRow(41);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR44_AMOUNT() != null) {
							cell2.setCellValue(record.getR44_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						/*
						 * // row45 row = sheet.getRow(44); // Column b
						 * 
						 * // Column c cell2 = row.getCell(2); if (record.getR45_AMOUNT() != null) {
						 * cell2.setCellValue(record.getR45_AMOUNT().doubleValue());
						 * 
						 * } else { cell2.setCellValue("");
						 * 
						 * }
						 * 
						 * // row46 row = sheet.getRow(45); // Column b
						 * 
						 * // Column c cell2 = row.getCell(2); if (record.getR46_AMOUNT() != null) {
						 * cell2.setCellValue(record.getR46_AMOUNT().doubleValue());
						 * 
						 * } else { cell2.setCellValue("");
						 * 
						 * }
						 */

						// row50
						row = sheet.getRow(46);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR50_AMOUNT() != null) {
							cell2.setCellValue(record.getR50_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row51
						row = sheet.getRow(47);

						// Column c
						cell2 = row.createCell(2);
						if (record.getR51_AMOUNT() != null) {
							cell2.setCellValue(record.getR51_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row52
						row = sheet.getRow(48);

						// Column c
						cell2 = row.createCell(2);
						if (record.getR52_AMOUNT() != null) {
							cell2.setCellValue(record.getR52_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row53
						row = sheet.getRow(49);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR53_AMOUNT() != null) {
							cell2.setCellValue(record.getR53_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row54
						row = sheet.getRow(53);
						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR54_AMOUNT() != null) {
							cell2.setCellValue(record.getR54_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						// row55
						row = sheet.getRow(50);

						// Column c
						cell2 = row.getCell(2);
						if (record.getR55_AMOUNT() != null) {
							cell2.setCellValue(record.getR55_AMOUNT().doubleValue());

						} else {
							cell2.setCellValue("");

						}

						// row58
						row = sheet.getRow(54);

						// Column b

						// Column c
						cell2 = row.createCell(2);
						if (record.getR58_AMOUNT() != null) {
							cell2.setCellValue(record.getR58_AMOUNT().doubleValue());
							cell2.setCellStyle(numberStyle);
						} else {
							cell2.setCellValue("");
							cell2.setCellStyle(textStyle);
						}

						/*
						 * //row59 row = sheet.getRow(58); // Column b
						 * 
						 * 
						 * // Column c cell2 = row.getCell(2); if (record.getR59_AMOUNT() != null) {
						 * cell2.setCellValue(record.getR59_AMOUNT().doubleValue());
						 * 
						 * } else { cell2.setCellValue("");
						 * 
						 * }
						 */

						// row60
						row = sheet.getRow(54);

						// Column c
						cell2 = row.getCell(2);
						if (record.getR59_AMOUNT() != null) {
							cell2.setCellValue(record.getR59_AMOUNT().doubleValue());

						} else {
							cell2.setCellValue("");

						}

					}
					workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
				} else {

				}

				// Write the final workbook content to the in-memory stream.
				workbook.write(out);

				logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

				ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
				if (attrs != null) {
					HttpServletRequest request = attrs.getRequest();
					String userid = (String) request.getSession().getAttribute("USERID");
					auditService.createBusinessAudit(userid, "DOWNLOAD", "M_CA3 EMAIL SUMMARY", null, "BRRS_M_CA3_SUMMARYTABLE");
				}
				return out.toByteArray();
			}
		}
	}

	// Archival format excel
	public byte[] getExcelM_CA3ARCHIVAL(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, String format, BigDecimal version) throws Exception {

		logger.info("Service: Starting Excel generation process in memory in Archival.");

		if ("email".equalsIgnoreCase(format) && version != null) {
			try {
				// Redirecting to Archival
				return BRRS_M_CA3ArchivalEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);
			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		}

		List<M_CA3_Archival_Summary_Entity> dataList = getArchivalSummaryByDateAndVersion(dateformat.parse(todate), version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for M_CA3 report. Returning empty result.");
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
// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {
					M_CA3_Archival_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					//REPORT_DATE
					row = sheet.getRow(5);
					Cell cell1 = row.getCell(1);
					if (cell1 == null) {
					    cell1 = row.createCell(1);
					}

					if (record.getReportDate() != null) {
					    cell1.setCellValue(record.getReportDate()); // java.util.Date
					    cell1.setCellStyle(dateStyle);
					} else {
					    cell1.setCellValue("");
					    cell1.setCellStyle(textStyle);
					}

					
					// row10
					// Column c
					row = sheet.getRow(9);
					Cell cell2 = row.createCell(2);
					if (record.getR10_AMOUNT() != null) {
						cell2.setCellValue(record.getR10_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row11
					row = sheet.getRow(10);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR11_AMOUNT() != null) {
						cell2.setCellValue(record.getR11_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row12
					row = sheet.getRow(11);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR12_AMOUNT() != null) {
						cell2.setCellValue(record.getR12_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row13
					row = sheet.getRow(12);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR13_AMOUNT() != null) {
						cell2.setCellValue(record.getR13_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row14
					row = sheet.getRow(13);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR14_AMOUNT() != null) {
						cell2.setCellValue(record.getR14_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row15
					row = sheet.getRow(14);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR15_AMOUNT() != null) {
						cell2.setCellValue(record.getR15_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row16
					row = sheet.getRow(15);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR16_AMOUNT() != null) {
						cell2.setCellValue(record.getR16_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row17
					row = sheet.getRow(16);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR17_AMOUNT() != null) {
						cell2.setCellValue(record.getR17_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row18
					row = sheet.getRow(17);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR18_AMOUNT() != null) {
						cell2.setCellValue(record.getR18_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row19
					row = sheet.getRow(18);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR19_AMOUNT() != null) {
						cell2.setCellValue(record.getR19_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row20
					row = sheet.getRow(19);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR20_AMOUNT() != null) {
						cell2.setCellValue(record.getR20_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row24
					row = sheet.getRow(23);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR24_AMOUNT() != null) {
						cell2.setCellValue(record.getR24_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row25
					row = sheet.getRow(24);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR25_AMOUNT() != null) {
						cell2.setCellValue(record.getR25_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row26
					row = sheet.getRow(25);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR26_AMOUNT() != null) {
						cell2.setCellValue(record.getR26_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row27
					row = sheet.getRow(26);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR27_AMOUNT() != null) {
						cell2.setCellValue(record.getR27_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row28
					row = sheet.getRow(27);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR28_AMOUNT() != null) {
						cell2.setCellValue(record.getR28_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row29
					row = sheet.getRow(28);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR29_AMOUNT() != null) {
						cell2.setCellValue(record.getR29_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row36
					row = sheet.getRow(35);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR36_AMOUNT() != null) {
						cell2.setCellValue(record.getR36_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}
					// row37
					row = sheet.getRow(36);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR37_AMOUNT() != null) {
						cell2.setCellValue(record.getR37_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row38
					row = sheet.getRow(37);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR38_AMOUNT() != null) {
						cell2.setCellValue(record.getR38_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row39
					row = sheet.getRow(38);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR39_AMOUNT() != null) {
						cell2.setCellValue(record.getR39_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row40
					row = sheet.getRow(39);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR40_AMOUNT() != null) {
						cell2.setCellValue(record.getR40_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row41
					row = sheet.getRow(40);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR41_AMOUNT() != null) {
						cell2.setCellValue(record.getR41_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row44
					row = sheet.getRow(43);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR44_AMOUNT() != null) {
						cell2.setCellValue(record.getR44_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row45
					row = sheet.getRow(44);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR45_AMOUNT() != null) {
						cell2.setCellValue(record.getR45_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row46
					row = sheet.getRow(45);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR46_AMOUNT() != null) {
						cell2.setCellValue(record.getR46_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row50
					row = sheet.getRow(49);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR50_AMOUNT() != null) {
						cell2.setCellValue(record.getR50_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row51
					row = sheet.getRow(50);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR51_AMOUNT() != null) {
						cell2.setCellValue(record.getR51_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row52
					row = sheet.getRow(51);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR52_AMOUNT() != null) {
						cell2.setCellValue(record.getR52_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row53
					row = sheet.getRow(52);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR53_AMOUNT() != null) {
						cell2.setCellValue(record.getR53_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row54
					row = sheet.getRow(53);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR54_AMOUNT() != null) {
						cell2.setCellValue(record.getR54_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row55
					row = sheet.getRow(54);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR55_AMOUNT() != null) {
						cell2.setCellValue(record.getR55_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row58
					row = sheet.getRow(57);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR58_AMOUNT() != null) {
						cell2.setCellValue(record.getR58_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row59
					row = sheet.getRow(58);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR59_AMOUNT() != null) {
						cell2.setCellValue(record.getR59_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row60
					row = sheet.getRow(14);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR15_AMOUNT() != null) {
						cell2.setCellValue(record.getR15_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}
				}
				workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
			} else {

			}

// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_CA3 ARCHIVAL SUMMARY", null, "BRRS_M_CA3_ARCHIVALTABLE_SUMMARY");
			}
			return out.toByteArray();
		}

	}

	// Archival Email Excel
	public byte[] BRRS_M_CA3ArchivalEmailExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Archival Email Excel generation process in memory.");

		List<M_CA3_Archival_Summary_Entity> dataList = getArchivalSummaryByDateAndVersion(dateformat.parse(todate), version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for BRRS_M_CA3 report. Returning empty result.");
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
			// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {
					M_CA3_Archival_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					//REPORT_DATE
					row = sheet.getRow(5);
					Cell cell1 = row.getCell(1);
					if (cell1 == null) {
					    cell1 = row.createCell(1);
					}

					if (record.getReportDate() != null) {
					    cell1.setCellValue(record.getReportDate()); // java.util.Date
					    cell1.setCellStyle(dateStyle);
					} else {
					    cell1.setCellValue("");
					    cell1.setCellStyle(textStyle);
					}

					
					// row10
					// Column c
					row = sheet.getRow(9);
					Cell cell2 = row.createCell(2);
					if (record.getR10_AMOUNT() != null) {
						cell2.setCellValue(record.getR10_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row11
					row = sheet.getRow(10);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR11_AMOUNT() != null) {
						cell2.setCellValue(record.getR11_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row12
					row = sheet.getRow(11);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR12_AMOUNT() != null) {
						cell2.setCellValue(record.getR12_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row13
					row = sheet.getRow(12);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR13_AMOUNT() != null) {
						cell2.setCellValue(record.getR13_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row14
					row = sheet.getRow(13);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR14_AMOUNT() != null) {
						cell2.setCellValue(record.getR14_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row15
					row = sheet.getRow(14);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR15_AMOUNT() != null) {
						cell2.setCellValue(record.getR15_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row16
					row = sheet.getRow(15);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR16_AMOUNT() != null) {
						cell2.setCellValue(record.getR16_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row17
					row = sheet.getRow(16);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR17_AMOUNT() != null) {
						cell2.setCellValue(record.getR17_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row18
					row = sheet.getRow(17);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR18_AMOUNT() != null) {
						cell2.setCellValue(record.getR18_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row19
					row = sheet.getRow(18);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR19_AMOUNT() != null) {
						cell2.setCellValue(record.getR19_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row20
					row = sheet.getRow(19);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR20_AMOUNT() != null) {
						cell2.setCellValue(record.getR20_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row24
					row = sheet.getRow(23);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR24_AMOUNT() != null) {
						cell2.setCellValue(record.getR24_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row25
					row = sheet.getRow(24);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR25_AMOUNT() != null) {
						cell2.setCellValue(record.getR25_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row26
					row = sheet.getRow(25);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR26_AMOUNT() != null) {
						cell2.setCellValue(record.getR26_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row27
					row = sheet.getRow(26);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR27_AMOUNT() != null) {
						cell2.setCellValue(record.getR27_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row28
					row = sheet.getRow(27);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR28_AMOUNT() != null) {
						cell2.setCellValue(record.getR28_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row29
					row = sheet.getRow(28);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR29_AMOUNT() != null) {
						cell2.setCellValue(record.getR29_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}
					
					
					// row36
					row = sheet.getRow(33);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR36_AMOUNT() != null) {
						cell2.setCellValue(record.getR36_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}
					// row37
					row = sheet.getRow(34);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR37_AMOUNT() != null) {
						cell2.setCellValue(record.getR37_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row38
					row = sheet.getRow(35);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR38_AMOUNT() != null) {
						cell2.setCellValue(record.getR38_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row39
					row = sheet.getRow(36);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR39_AMOUNT() != null) {
						cell2.setCellValue(record.getR39_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row40
					row = sheet.getRow(40);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR40_AMOUNT() != null) {
						cell2.setCellValue(record.getR40_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					/*
					 * // row41 row = sheet.getRow(38);
					 * 
					 * // Column b
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR41_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR41_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 */

					// row44
					row = sheet.getRow(41);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR44_AMOUNT() != null) {
						cell2.setCellValue(record.getR44_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					/*
					 * // row45 row = sheet.getRow(44); // Column b
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR45_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR45_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 * 
					 * // row46 row = sheet.getRow(45); // Column b
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR46_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR46_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 */

					// row50
					row = sheet.getRow(46);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR50_AMOUNT() != null) {
						cell2.setCellValue(record.getR50_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row51
					row = sheet.getRow(47);

					// Column c
					cell2 = row.createCell(2);
					if (record.getR51_AMOUNT() != null) {
						cell2.setCellValue(record.getR51_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row52
					row = sheet.getRow(48);

					// Column c
					cell2 = row.createCell(2);
					if (record.getR52_AMOUNT() != null) {
						cell2.setCellValue(record.getR52_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row53
					row = sheet.getRow(49);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR53_AMOUNT() != null) {
						cell2.setCellValue(record.getR53_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row54
					row = sheet.getRow(53);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR54_AMOUNT() != null) {
						cell2.setCellValue(record.getR54_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row55
					row = sheet.getRow(50);

					// Column c
					cell2 = row.getCell(2);
					if (record.getR55_AMOUNT() != null) {
						cell2.setCellValue(record.getR55_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row58
					row = sheet.getRow(54);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR58_AMOUNT() != null) {
						cell2.setCellValue(record.getR58_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					/*
					 * //row59 row = sheet.getRow(58); // Column b
					 * 
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR59_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR59_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 */

					// row60
					row = sheet.getRow(54);

					// Column c
					cell2 = row.getCell(2);
					if (record.getR59_AMOUNT() != null) {
						cell2.setCellValue(record.getR59_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

				}

				workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_CA3 EMAIL ARCHIVAL SUMMARY", null, "BRRS_M_CA3_ARCHIVALTABLE_SUMMARY");
			}
			return out.toByteArray();
		}
	}

	// Resub Format excel
	public byte[] BRRS_M_CA3ResubExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, String format, BigDecimal version) throws Exception {

		logger.info("Service: Starting Excel generation process in memory for RESUB (Format) Excel.");

		if ("email".equalsIgnoreCase(format) && version != null) {
			logger.info("Service: Generating RESUB report for version {}", version);

			try {
				// ✅ Redirecting to Resub Excel
				return BRRS_M_CA3ResubEmailExcel(filename, reportId, fromdate, todate, currency, dtltype, type,
						version);

			} catch (ParseException e) {
				logger.error("Invalid report date format: {}", fromdate, e);
				throw new RuntimeException("Date format must be dd-MMM-yyyy (e.g. 31-Jul-2025)");
			}
		}

		List<M_CA3_Resub_Summary_Entity> dataList = getResubSummaryByDateAndVersion(dateformat.parse(todate), version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for M_CA3 report. Returning empty result.");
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
			// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {

					M_CA3_Resub_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					//REPORT_DATE
					row = sheet.getRow(5);
					Cell cell1 = row.getCell(1);
					if (cell1 == null) {
					    cell1 = row.createCell(1);
					}

					if (record.getReportDate() != null) {
					    cell1.setCellValue(record.getReportDate()); // java.util.Date
					    cell1.setCellStyle(dateStyle);
					} else {
					    cell1.setCellValue("");
					    cell1.setCellStyle(textStyle);
					}

					
					// row10
					// Column c
					row = sheet.getRow(9);
					Cell cell2 = row.createCell(2);
					if (record.getR10_AMOUNT() != null) {
						cell2.setCellValue(record.getR10_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row11
					row = sheet.getRow(10);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR11_AMOUNT() != null) {
						cell2.setCellValue(record.getR11_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row12
					row = sheet.getRow(11);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR12_AMOUNT() != null) {
						cell2.setCellValue(record.getR12_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row13
					row = sheet.getRow(12);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR13_AMOUNT() != null) {
						cell2.setCellValue(record.getR13_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row14
					row = sheet.getRow(13);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR14_AMOUNT() != null) {
						cell2.setCellValue(record.getR14_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row15
					row = sheet.getRow(14);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR15_AMOUNT() != null) {
						cell2.setCellValue(record.getR15_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row16
					row = sheet.getRow(15);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR16_AMOUNT() != null) {
						cell2.setCellValue(record.getR16_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row17
					row = sheet.getRow(16);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR17_AMOUNT() != null) {
						cell2.setCellValue(record.getR17_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row18
					row = sheet.getRow(17);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR18_AMOUNT() != null) {
						cell2.setCellValue(record.getR18_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row19
					row = sheet.getRow(18);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR19_AMOUNT() != null) {
						cell2.setCellValue(record.getR19_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row20
					row = sheet.getRow(19);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR20_AMOUNT() != null) {
						cell2.setCellValue(record.getR20_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row24
					row = sheet.getRow(23);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR24_AMOUNT() != null) {
						cell2.setCellValue(record.getR24_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row25
					row = sheet.getRow(24);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR25_AMOUNT() != null) {
						cell2.setCellValue(record.getR25_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row26
					row = sheet.getRow(25);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR26_AMOUNT() != null) {
						cell2.setCellValue(record.getR26_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row27
					row = sheet.getRow(26);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR27_AMOUNT() != null) {
						cell2.setCellValue(record.getR27_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row28
					row = sheet.getRow(27);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR28_AMOUNT() != null) {
						cell2.setCellValue(record.getR28_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row29
					row = sheet.getRow(28);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR29_AMOUNT() != null) {
						cell2.setCellValue(record.getR29_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row36
					row = sheet.getRow(35);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR36_AMOUNT() != null) {
						cell2.setCellValue(record.getR36_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}
					// row37
					row = sheet.getRow(36);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR37_AMOUNT() != null) {
						cell2.setCellValue(record.getR37_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row38
					row = sheet.getRow(37);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR38_AMOUNT() != null) {
						cell2.setCellValue(record.getR38_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row39
					row = sheet.getRow(38);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR39_AMOUNT() != null) {
						cell2.setCellValue(record.getR39_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row40
					row = sheet.getRow(39);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR40_AMOUNT() != null) {
						cell2.setCellValue(record.getR40_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row41
					row = sheet.getRow(40);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR41_AMOUNT() != null) {
						cell2.setCellValue(record.getR41_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row44
					row = sheet.getRow(43);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR44_AMOUNT() != null) {
						cell2.setCellValue(record.getR44_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row45
					row = sheet.getRow(44);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR45_AMOUNT() != null) {
						cell2.setCellValue(record.getR45_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row46
					row = sheet.getRow(45);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR46_AMOUNT() != null) {
						cell2.setCellValue(record.getR46_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row50
					row = sheet.getRow(49);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR50_AMOUNT() != null) {
						cell2.setCellValue(record.getR50_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row51
					row = sheet.getRow(50);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR51_AMOUNT() != null) {
						cell2.setCellValue(record.getR51_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row52
					row = sheet.getRow(51);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR52_AMOUNT() != null) {
						cell2.setCellValue(record.getR52_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row53
					row = sheet.getRow(52);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR53_AMOUNT() != null) {
						cell2.setCellValue(record.getR53_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row54
					row = sheet.getRow(53);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR54_AMOUNT() != null) {
						cell2.setCellValue(record.getR54_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row55
					row = sheet.getRow(54);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR55_AMOUNT() != null) {
						cell2.setCellValue(record.getR55_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row58
					row = sheet.getRow(57);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR58_AMOUNT() != null) {
						cell2.setCellValue(record.getR58_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row59
					row = sheet.getRow(58);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR59_AMOUNT() != null) {
						cell2.setCellValue(record.getR59_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row60
					row = sheet.getRow(14);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR15_AMOUNT() != null) {
						cell2.setCellValue(record.getR15_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}
				}
				workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_CA3 RESUB SUMMARY", null, "BRRS_M_CA3_RESUB_SUMMARYTABLE");
			}
			return out.toByteArray();
		}

	}

	// Resub Email Excel
	public byte[] BRRS_M_CA3ResubEmailExcel(String filename, String reportId, String fromdate, String todate,
			String currency, String dtltype, String type, BigDecimal version) throws Exception {

		logger.info("Service: Starting Archival Email Excel generation process in memory.");

		List<M_CA3_Resub_Summary_Entity> dataList = getResubSummaryByDateAndVersion(dateformat.parse(todate), version);

		if (dataList.isEmpty()) {
			logger.warn("Service: No data found for BRRS_M_CA3 report. Returning empty result.");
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
			// --- End of Style Definitions ---

			int startRow = 5;

			if (!dataList.isEmpty()) {
				for (int i = 0; i < dataList.size(); i++) {
					M_CA3_Resub_Summary_Entity record = dataList.get(i);
					System.out.println("rownumber=" + startRow + i);
					Row row = sheet.getRow(startRow + i);
					if (row == null) {
						row = sheet.createRow(startRow + i);
					}

					//REPORT_DATE
					row = sheet.getRow(5);
					Cell cell1 = row.getCell(1);
					if (cell1 == null) {
					    cell1 = row.createCell(1);
					}

					if (record.getReportDate() != null) {
					    cell1.setCellValue(record.getReportDate()); // java.util.Date
					    cell1.setCellStyle(dateStyle);
					} else {
					    cell1.setCellValue("");
					    cell1.setCellStyle(textStyle);
					}

					
					// row10
					// Column c
					row = sheet.getRow(9);
					Cell cell2 = row.createCell(2);
					if (record.getR10_AMOUNT() != null) {
						cell2.setCellValue(record.getR10_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row11
					row = sheet.getRow(10);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR11_AMOUNT() != null) {
						cell2.setCellValue(record.getR11_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row12
					row = sheet.getRow(11);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR12_AMOUNT() != null) {
						cell2.setCellValue(record.getR12_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row13
					row = sheet.getRow(12);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR13_AMOUNT() != null) {
						cell2.setCellValue(record.getR13_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row14
					row = sheet.getRow(13);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR14_AMOUNT() != null) {
						cell2.setCellValue(record.getR14_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row15
					row = sheet.getRow(14);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR15_AMOUNT() != null) {
						cell2.setCellValue(record.getR15_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row16
					row = sheet.getRow(15);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR16_AMOUNT() != null) {
						cell2.setCellValue(record.getR16_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row17
					row = sheet.getRow(16);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR17_AMOUNT() != null) {
						cell2.setCellValue(record.getR17_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row18
					row = sheet.getRow(17);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR18_AMOUNT() != null) {
						cell2.setCellValue(record.getR18_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row19
					row = sheet.getRow(18);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR19_AMOUNT() != null) {
						cell2.setCellValue(record.getR19_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row20
					row = sheet.getRow(19);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR20_AMOUNT() != null) {
						cell2.setCellValue(record.getR20_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row24
					row = sheet.getRow(23);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR24_AMOUNT() != null) {
						cell2.setCellValue(record.getR24_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row25
					row = sheet.getRow(24);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR25_AMOUNT() != null) {
						cell2.setCellValue(record.getR25_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row26
					row = sheet.getRow(25);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR26_AMOUNT() != null) {
						cell2.setCellValue(record.getR26_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row27
					row = sheet.getRow(26);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR27_AMOUNT() != null) {
						cell2.setCellValue(record.getR27_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row28
					row = sheet.getRow(27);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR28_AMOUNT() != null) {
						cell2.setCellValue(record.getR28_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");
					}

					// row29
					row = sheet.getRow(28);
					// Column b

					// Column c
					cell2 = row.getCell(2);
					if (record.getR29_AMOUNT() != null) {
						cell2.setCellValue(record.getR29_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}
					
					
					// row36
					row = sheet.getRow(33);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR36_AMOUNT() != null) {
						cell2.setCellValue(record.getR36_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}
					// row37
					row = sheet.getRow(34);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR37_AMOUNT() != null) {
						cell2.setCellValue(record.getR37_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row38
					row = sheet.getRow(35);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR38_AMOUNT() != null) {
						cell2.setCellValue(record.getR38_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row39
					row = sheet.getRow(36);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR39_AMOUNT() != null) {
						cell2.setCellValue(record.getR39_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row40
					row = sheet.getRow(40);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR40_AMOUNT() != null) {
						cell2.setCellValue(record.getR40_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					/*
					 * // row41 row = sheet.getRow(38);
					 * 
					 * // Column b
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR41_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR41_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 */

					// row44
					row = sheet.getRow(41);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR44_AMOUNT() != null) {
						cell2.setCellValue(record.getR44_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					/*
					 * // row45 row = sheet.getRow(44); // Column b
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR45_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR45_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 * 
					 * // row46 row = sheet.getRow(45); // Column b
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR46_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR46_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 */

					// row50
					row = sheet.getRow(46);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR50_AMOUNT() != null) {
						cell2.setCellValue(record.getR50_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row51
					row = sheet.getRow(47);

					// Column c
					cell2 = row.createCell(2);
					if (record.getR51_AMOUNT() != null) {
						cell2.setCellValue(record.getR51_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row52
					row = sheet.getRow(48);

					// Column c
					cell2 = row.createCell(2);
					if (record.getR52_AMOUNT() != null) {
						cell2.setCellValue(record.getR52_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row53
					row = sheet.getRow(49);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR53_AMOUNT() != null) {
						cell2.setCellValue(record.getR53_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row54
					row = sheet.getRow(53);
					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR54_AMOUNT() != null) {
						cell2.setCellValue(record.getR54_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					// row55
					row = sheet.getRow(50);

					// Column c
					cell2 = row.getCell(2);
					if (record.getR55_AMOUNT() != null) {
						cell2.setCellValue(record.getR55_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

					// row58
					row = sheet.getRow(54);

					// Column b

					// Column c
					cell2 = row.createCell(2);
					if (record.getR58_AMOUNT() != null) {
						cell2.setCellValue(record.getR58_AMOUNT().doubleValue());
						cell2.setCellStyle(numberStyle);
					} else {
						cell2.setCellValue("");
						cell2.setCellStyle(textStyle);
					}

					/*
					 * //row59 row = sheet.getRow(58); // Column b
					 * 
					 * 
					 * // Column c cell2 = row.getCell(2); if (record.getR59_AMOUNT() != null) {
					 * cell2.setCellValue(record.getR59_AMOUNT().doubleValue());
					 * 
					 * } else { cell2.setCellValue("");
					 * 
					 * }
					 */

					// row60
					row = sheet.getRow(54);

					// Column c
					cell2 = row.getCell(2);
					if (record.getR59_AMOUNT() != null) {
						cell2.setCellValue(record.getR59_AMOUNT().doubleValue());

					} else {
						cell2.setCellValue("");

					}

				}

				workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
			} else {

			}

			// Write the final workbook content to the in-memory stream.
			workbook.write(out);

			logger.info("Service: Excel data successfully written to memory buffer ({} bytes).", out.size());

			ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
			if (attrs != null) {
				HttpServletRequest request = attrs.getRequest();
				String userid = (String) request.getSession().getAttribute("USERID");
				auditService.createBusinessAudit(userid, "DOWNLOAD", "M_CA3 EMAIL RESUB SUMMARY", null, "BRRS_M_CA3_RESUB_SUMMARYTABLE");
			}
			return out.toByteArray();
		}
	}

	// =========================================================
	// Inner entity: M_CA3_Summary_Entity
	// =========================================================
	public static class M_CA3_Summary_Entity {
		private String R10_PRODUCT;
		private BigDecimal R10_AMOUNT;
		private String R11_PRODUCT;
		private BigDecimal R11_AMOUNT;
		private String R12_PRODUCT;
		private BigDecimal R12_AMOUNT;
		private String R13_PRODUCT;
		private BigDecimal R13_AMOUNT;
		private String R14_PRODUCT;
		private BigDecimal R14_AMOUNT;
		private String R15_PRODUCT;
		private BigDecimal R15_AMOUNT;
		private String R16_PRODUCT;
		private BigDecimal R16_AMOUNT;
		private String R17_PRODUCT;
		private BigDecimal R17_AMOUNT;
		private String R18_PRODUCT;
		private BigDecimal R18_AMOUNT;
		private String R19_PRODUCT;
		private BigDecimal R19_AMOUNT;
		private String R20_PRODUCT;
		private BigDecimal R20_AMOUNT;
		private String R24_PRODUCT;
		private BigDecimal R24_AMOUNT;
		private String R25_PRODUCT;
		private BigDecimal R25_AMOUNT;
		private String R26_PRODUCT;
		private BigDecimal R26_AMOUNT;
		private String R27_PRODUCT;
		private BigDecimal R27_AMOUNT;
		private String R28_PRODUCT;
		private BigDecimal R28_AMOUNT;
		private String R29_PRODUCT;
		private BigDecimal R29_AMOUNT;
		private String R36_PRODUCT;
		private BigDecimal R36_AMOUNT;
		private String R37_PRODUCT;
		private BigDecimal R37_AMOUNT;
		private String R38_PRODUCT;
		private BigDecimal R38_AMOUNT;
		private String R39_PRODUCT;
		private BigDecimal R39_AMOUNT;
		private String R40_PRODUCT;
		private BigDecimal R40_AMOUNT;
		private String R41_PRODUCT;
		private BigDecimal R41_AMOUNT;
		private String R44_PRODUCT;
		private BigDecimal R44_AMOUNT;
		private String R45_PRODUCT;
		private BigDecimal R45_AMOUNT;
		private String R46_PRODUCT;
		private BigDecimal R46_AMOUNT;
		private String R50_PRODUCT;
		private BigDecimal R50_AMOUNT;
		private String R51_PRODUCT;
		private BigDecimal R51_AMOUNT;
		private String R52_PRODUCT;
		private BigDecimal R52_AMOUNT;
		private String R53_PRODUCT;
		private BigDecimal R53_AMOUNT;
		private String R54_PRODUCT;
		private BigDecimal R54_AMOUNT;
		private String R55_PRODUCT;
		private BigDecimal R55_AMOUNT;
		private String R58_PRODUCT;
		private BigDecimal R58_AMOUNT;
		private String R59_PRODUCT;
		private BigDecimal R59_AMOUNT;
		private String R60_PRODUCT;
		private BigDecimal R60_AMOUNT;

		private Date REPORT_DATE;
		private BigDecimal REPORT_VERSION;
		private String REPORT_FREQUENCY;
		private String REPORT_CODE;
		private String REPORT_DESC;
		private String ENTITY_FLG;
		private String MODIFY_FLG;
		private String DEL_FLG;

		public String getR10_PRODUCT() { return R10_PRODUCT; }
		public void setR10_PRODUCT(String r10_PRODUCT) { R10_PRODUCT = r10_PRODUCT; }
		public BigDecimal getR10_AMOUNT() { return R10_AMOUNT; }
		public void setR10_AMOUNT(BigDecimal r10_AMOUNT) { R10_AMOUNT = r10_AMOUNT; }
		public String getR11_PRODUCT() { return R11_PRODUCT; }
		public void setR11_PRODUCT(String r11_PRODUCT) { R11_PRODUCT = r11_PRODUCT; }
		public BigDecimal getR11_AMOUNT() { return R11_AMOUNT; }
		public void setR11_AMOUNT(BigDecimal r11_AMOUNT) { R11_AMOUNT = r11_AMOUNT; }
		public String getR12_PRODUCT() { return R12_PRODUCT; }
		public void setR12_PRODUCT(String r12_PRODUCT) { R12_PRODUCT = r12_PRODUCT; }
		public BigDecimal getR12_AMOUNT() { return R12_AMOUNT; }
		public void setR12_AMOUNT(BigDecimal r12_AMOUNT) { R12_AMOUNT = r12_AMOUNT; }
		public String getR13_PRODUCT() { return R13_PRODUCT; }
		public void setR13_PRODUCT(String r13_PRODUCT) { R13_PRODUCT = r13_PRODUCT; }
		public BigDecimal getR13_AMOUNT() { return R13_AMOUNT; }
		public void setR13_AMOUNT(BigDecimal r13_AMOUNT) { R13_AMOUNT = r13_AMOUNT; }
		public String getR14_PRODUCT() { return R14_PRODUCT; }
		public void setR14_PRODUCT(String r14_PRODUCT) { R14_PRODUCT = r14_PRODUCT; }
		public BigDecimal getR14_AMOUNT() { return R14_AMOUNT; }
		public void setR14_AMOUNT(BigDecimal r14_AMOUNT) { R14_AMOUNT = r14_AMOUNT; }
		public String getR15_PRODUCT() { return R15_PRODUCT; }
		public void setR15_PRODUCT(String r15_PRODUCT) { R15_PRODUCT = r15_PRODUCT; }
		public BigDecimal getR15_AMOUNT() { return R15_AMOUNT; }
		public void setR15_AMOUNT(BigDecimal r15_AMOUNT) { R15_AMOUNT = r15_AMOUNT; }
		public String getR16_PRODUCT() { return R16_PRODUCT; }
		public void setR16_PRODUCT(String r16_PRODUCT) { R16_PRODUCT = r16_PRODUCT; }
		public BigDecimal getR16_AMOUNT() { return R16_AMOUNT; }
		public void setR16_AMOUNT(BigDecimal r16_AMOUNT) { R16_AMOUNT = r16_AMOUNT; }
		public String getR17_PRODUCT() { return R17_PRODUCT; }
		public void setR17_PRODUCT(String r17_PRODUCT) { R17_PRODUCT = r17_PRODUCT; }
		public BigDecimal getR17_AMOUNT() { return R17_AMOUNT; }
		public void setR17_AMOUNT(BigDecimal r17_AMOUNT) { R17_AMOUNT = r17_AMOUNT; }
		public String getR18_PRODUCT() { return R18_PRODUCT; }
		public void setR18_PRODUCT(String r18_PRODUCT) { R18_PRODUCT = r18_PRODUCT; }
		public BigDecimal getR18_AMOUNT() { return R18_AMOUNT; }
		public void setR18_AMOUNT(BigDecimal r18_AMOUNT) { R18_AMOUNT = r18_AMOUNT; }
		public String getR19_PRODUCT() { return R19_PRODUCT; }
		public void setR19_PRODUCT(String r19_PRODUCT) { R19_PRODUCT = r19_PRODUCT; }
		public BigDecimal getR19_AMOUNT() { return R19_AMOUNT; }
		public void setR19_AMOUNT(BigDecimal r19_AMOUNT) { R19_AMOUNT = r19_AMOUNT; }
		public String getR20_PRODUCT() { return R20_PRODUCT; }
		public void setR20_PRODUCT(String r20_PRODUCT) { R20_PRODUCT = r20_PRODUCT; }
		public BigDecimal getR20_AMOUNT() { return R20_AMOUNT; }
		public void setR20_AMOUNT(BigDecimal r20_AMOUNT) { R20_AMOUNT = r20_AMOUNT; }
		public String getR24_PRODUCT() { return R24_PRODUCT; }
		public void setR24_PRODUCT(String r24_PRODUCT) { R24_PRODUCT = r24_PRODUCT; }
		public BigDecimal getR24_AMOUNT() { return R24_AMOUNT; }
		public void setR24_AMOUNT(BigDecimal r24_AMOUNT) { R24_AMOUNT = r24_AMOUNT; }
		public String getR25_PRODUCT() { return R25_PRODUCT; }
		public void setR25_PRODUCT(String r25_PRODUCT) { R25_PRODUCT = r25_PRODUCT; }
		public BigDecimal getR25_AMOUNT() { return R25_AMOUNT; }
		public void setR25_AMOUNT(BigDecimal r25_AMOUNT) { R25_AMOUNT = r25_AMOUNT; }
		public String getR26_PRODUCT() { return R26_PRODUCT; }
		public void setR26_PRODUCT(String r26_PRODUCT) { R26_PRODUCT = r26_PRODUCT; }
		public BigDecimal getR26_AMOUNT() { return R26_AMOUNT; }
		public void setR26_AMOUNT(BigDecimal r26_AMOUNT) { R26_AMOUNT = r26_AMOUNT; }
		public String getR27_PRODUCT() { return R27_PRODUCT; }
		public void setR27_PRODUCT(String r27_PRODUCT) { R27_PRODUCT = r27_PRODUCT; }
		public BigDecimal getR27_AMOUNT() { return R27_AMOUNT; }
		public void setR27_AMOUNT(BigDecimal r27_AMOUNT) { R27_AMOUNT = r27_AMOUNT; }
		public String getR28_PRODUCT() { return R28_PRODUCT; }
		public void setR28_PRODUCT(String r28_PRODUCT) { R28_PRODUCT = r28_PRODUCT; }
		public BigDecimal getR28_AMOUNT() { return R28_AMOUNT; }
		public void setR28_AMOUNT(BigDecimal r28_AMOUNT) { R28_AMOUNT = r28_AMOUNT; }
		public String getR29_PRODUCT() { return R29_PRODUCT; }
		public void setR29_PRODUCT(String r29_PRODUCT) { R29_PRODUCT = r29_PRODUCT; }
		public BigDecimal getR29_AMOUNT() { return R29_AMOUNT; }
		public void setR29_AMOUNT(BigDecimal r29_AMOUNT) { R29_AMOUNT = r29_AMOUNT; }
		public String getR36_PRODUCT() { return R36_PRODUCT; }
		public void setR36_PRODUCT(String r36_PRODUCT) { R36_PRODUCT = r36_PRODUCT; }
		public BigDecimal getR36_AMOUNT() { return R36_AMOUNT; }
		public void setR36_AMOUNT(BigDecimal r36_AMOUNT) { R36_AMOUNT = r36_AMOUNT; }
		public String getR37_PRODUCT() { return R37_PRODUCT; }
		public void setR37_PRODUCT(String r37_PRODUCT) { R37_PRODUCT = r37_PRODUCT; }
		public BigDecimal getR37_AMOUNT() { return R37_AMOUNT; }
		public void setR37_AMOUNT(BigDecimal r37_AMOUNT) { R37_AMOUNT = r37_AMOUNT; }
		public String getR38_PRODUCT() { return R38_PRODUCT; }
		public void setR38_PRODUCT(String r38_PRODUCT) { R38_PRODUCT = r38_PRODUCT; }
		public BigDecimal getR38_AMOUNT() { return R38_AMOUNT; }
		public void setR38_AMOUNT(BigDecimal r38_AMOUNT) { R38_AMOUNT = r38_AMOUNT; }
		public String getR39_PRODUCT() { return R39_PRODUCT; }
		public void setR39_PRODUCT(String r39_PRODUCT) { R39_PRODUCT = r39_PRODUCT; }
		public BigDecimal getR39_AMOUNT() { return R39_AMOUNT; }
		public void setR39_AMOUNT(BigDecimal r39_AMOUNT) { R39_AMOUNT = r39_AMOUNT; }
		public String getR40_PRODUCT() { return R40_PRODUCT; }
		public void setR40_PRODUCT(String r40_PRODUCT) { R40_PRODUCT = r40_PRODUCT; }
		public BigDecimal getR40_AMOUNT() { return R40_AMOUNT; }
		public void setR40_AMOUNT(BigDecimal r40_AMOUNT) { R40_AMOUNT = r40_AMOUNT; }
		public String getR41_PRODUCT() { return R41_PRODUCT; }
		public void setR41_PRODUCT(String r41_PRODUCT) { R41_PRODUCT = r41_PRODUCT; }
		public BigDecimal getR41_AMOUNT() { return R41_AMOUNT; }
		public void setR41_AMOUNT(BigDecimal r41_AMOUNT) { R41_AMOUNT = r41_AMOUNT; }
		public String getR44_PRODUCT() { return R44_PRODUCT; }
		public void setR44_PRODUCT(String r44_PRODUCT) { R44_PRODUCT = r44_PRODUCT; }
		public BigDecimal getR44_AMOUNT() { return R44_AMOUNT; }
		public void setR44_AMOUNT(BigDecimal r44_AMOUNT) { R44_AMOUNT = r44_AMOUNT; }
		public String getR45_PRODUCT() { return R45_PRODUCT; }
		public void setR45_PRODUCT(String r45_PRODUCT) { R45_PRODUCT = r45_PRODUCT; }
		public BigDecimal getR45_AMOUNT() { return R45_AMOUNT; }
		public void setR45_AMOUNT(BigDecimal r45_AMOUNT) { R45_AMOUNT = r45_AMOUNT; }
		public String getR46_PRODUCT() { return R46_PRODUCT; }
		public void setR46_PRODUCT(String r46_PRODUCT) { R46_PRODUCT = r46_PRODUCT; }
		public BigDecimal getR46_AMOUNT() { return R46_AMOUNT; }
		public void setR46_AMOUNT(BigDecimal r46_AMOUNT) { R46_AMOUNT = r46_AMOUNT; }
		public String getR50_PRODUCT() { return R50_PRODUCT; }
		public void setR50_PRODUCT(String r50_PRODUCT) { R50_PRODUCT = r50_PRODUCT; }
		public BigDecimal getR50_AMOUNT() { return R50_AMOUNT; }
		public void setR50_AMOUNT(BigDecimal r50_AMOUNT) { R50_AMOUNT = r50_AMOUNT; }
		public String getR51_PRODUCT() { return R51_PRODUCT; }
		public void setR51_PRODUCT(String r51_PRODUCT) { R51_PRODUCT = r51_PRODUCT; }
		public BigDecimal getR51_AMOUNT() { return R51_AMOUNT; }
		public void setR51_AMOUNT(BigDecimal r51_AMOUNT) { R51_AMOUNT = r51_AMOUNT; }
		public String getR52_PRODUCT() { return R52_PRODUCT; }
		public void setR52_PRODUCT(String r52_PRODUCT) { R52_PRODUCT = r52_PRODUCT; }
		public BigDecimal getR52_AMOUNT() { return R52_AMOUNT; }
		public void setR52_AMOUNT(BigDecimal r52_AMOUNT) { R52_AMOUNT = r52_AMOUNT; }
		public String getR53_PRODUCT() { return R53_PRODUCT; }
		public void setR53_PRODUCT(String r53_PRODUCT) { R53_PRODUCT = r53_PRODUCT; }
		public BigDecimal getR53_AMOUNT() { return R53_AMOUNT; }
		public void setR53_AMOUNT(BigDecimal r53_AMOUNT) { R53_AMOUNT = r53_AMOUNT; }
		public String getR54_PRODUCT() { return R54_PRODUCT; }
		public void setR54_PRODUCT(String r54_PRODUCT) { R54_PRODUCT = r54_PRODUCT; }
		public BigDecimal getR54_AMOUNT() { return R54_AMOUNT; }
		public void setR54_AMOUNT(BigDecimal r54_AMOUNT) { R54_AMOUNT = r54_AMOUNT; }
		public String getR55_PRODUCT() { return R55_PRODUCT; }
		public void setR55_PRODUCT(String r55_PRODUCT) { R55_PRODUCT = r55_PRODUCT; }
		public BigDecimal getR55_AMOUNT() { return R55_AMOUNT; }
		public void setR55_AMOUNT(BigDecimal r55_AMOUNT) { R55_AMOUNT = r55_AMOUNT; }
		public String getR58_PRODUCT() { return R58_PRODUCT; }
		public void setR58_PRODUCT(String r58_PRODUCT) { R58_PRODUCT = r58_PRODUCT; }
		public BigDecimal getR58_AMOUNT() { return R58_AMOUNT; }
		public void setR58_AMOUNT(BigDecimal r58_AMOUNT) { R58_AMOUNT = r58_AMOUNT; }
		public String getR59_PRODUCT() { return R59_PRODUCT; }
		public void setR59_PRODUCT(String r59_PRODUCT) { R59_PRODUCT = r59_PRODUCT; }
		public BigDecimal getR59_AMOUNT() { return R59_AMOUNT; }
		public void setR59_AMOUNT(BigDecimal r59_AMOUNT) { R59_AMOUNT = r59_AMOUNT; }
		public String getR60_PRODUCT() { return R60_PRODUCT; }
		public void setR60_PRODUCT(String r60_PRODUCT) { R60_PRODUCT = r60_PRODUCT; }
		public BigDecimal getR60_AMOUNT() { return R60_AMOUNT; }
		public void setR60_AMOUNT(BigDecimal r60_AMOUNT) { R60_AMOUNT = r60_AMOUNT; }
		public Date getREPORT_DATE() { return REPORT_DATE; }
		public void setREPORT_DATE(Date rEPORT_DATE) { REPORT_DATE = rEPORT_DATE; }
		public BigDecimal getREPORT_VERSION() { return REPORT_VERSION; }
		public void setREPORT_VERSION(BigDecimal rEPORT_VERSION) { REPORT_VERSION = rEPORT_VERSION; }
		public String getREPORT_FREQUENCY() { return REPORT_FREQUENCY; }
		public void setREPORT_FREQUENCY(String rEPORT_FREQUENCY) { REPORT_FREQUENCY = rEPORT_FREQUENCY; }
		public String getREPORT_CODE() { return REPORT_CODE; }
		public void setREPORT_CODE(String rEPORT_CODE) { REPORT_CODE = rEPORT_CODE; }
		public String getREPORT_DESC() { return REPORT_DESC; }
		public void setREPORT_DESC(String rEPORT_DESC) { REPORT_DESC = rEPORT_DESC; }
		public String getENTITY_FLG() { return ENTITY_FLG; }
		public void setENTITY_FLG(String eNTITY_FLG) { ENTITY_FLG = eNTITY_FLG; }
		public String getMODIFY_FLG() { return MODIFY_FLG; }
		public void setMODIFY_FLG(String mODIFY_FLG) { MODIFY_FLG = mODIFY_FLG; }
		public String getDEL_FLG() { return DEL_FLG; }
				public void setDEL_FLG(String dEL_FLG) { DEL_FLG = dEL_FLG; }

		public Date getReport_date() { return REPORT_DATE; }
		public void setReport_date(Date report_date) { this.REPORT_DATE = report_date; }
		public BigDecimal getReport_version() { return REPORT_VERSION; }
		public void setReport_version(BigDecimal report_version) { this.REPORT_VERSION = report_version; }
		public String getReport_frequency() { return REPORT_FREQUENCY; }
		public void setReport_frequency(String report_frequency) { this.REPORT_FREQUENCY = report_frequency; }
		public String getReport_code() { return REPORT_CODE; }
		public void setReport_code(String report_code) { this.REPORT_CODE = report_code; }
		public String getReport_desc() { return REPORT_DESC; }
		public void setReport_desc(String report_desc) { this.REPORT_DESC = report_desc; }
		public String getEntity_flg() { return ENTITY_FLG; }
		public void setEntity_flg(String entity_flg) { this.ENTITY_FLG = entity_flg; }
		public String getModify_flg() { return MODIFY_FLG; }
		public void setModify_flg(String modify_flg) { this.MODIFY_FLG = modify_flg; }
		public String getDel_flg() { return DEL_FLG; }
		public void setDel_flg(String del_flg) { this.DEL_FLG = del_flg; }
	}

	// =========================================================
	// Inner entity: M_CA3_Detail_Entity
	// =========================================================
	public static class M_CA3_Detail_Entity {
		private String R10_PRODUCT;
		private BigDecimal R10_AMOUNT;
		private String R11_PRODUCT;
		private BigDecimal R11_AMOUNT;
		private String R12_PRODUCT;
		private BigDecimal R12_AMOUNT;
		private String R13_PRODUCT;
		private BigDecimal R13_AMOUNT;
		private String R14_PRODUCT;
		private BigDecimal R14_AMOUNT;
		private String R15_PRODUCT;
		private BigDecimal R15_AMOUNT;
		private String R16_PRODUCT;
		private BigDecimal R16_AMOUNT;
		private String R17_PRODUCT;
		private BigDecimal R17_AMOUNT;
		private String R18_PRODUCT;
		private BigDecimal R18_AMOUNT;
		private String R19_PRODUCT;
		private BigDecimal R19_AMOUNT;
		private String R20_PRODUCT;
		private BigDecimal R20_AMOUNT;
		private String R24_PRODUCT;
		private BigDecimal R24_AMOUNT;
		private String R25_PRODUCT;
		private BigDecimal R25_AMOUNT;
		private String R26_PRODUCT;
		private BigDecimal R26_AMOUNT;
		private String R27_PRODUCT;
		private BigDecimal R27_AMOUNT;
		private String R28_PRODUCT;
		private BigDecimal R28_AMOUNT;
		private String R29_PRODUCT;
		private BigDecimal R29_AMOUNT;
		private String R36_PRODUCT;
		private BigDecimal R36_AMOUNT;
		private String R37_PRODUCT;
		private BigDecimal R37_AMOUNT;
		private String R38_PRODUCT;
		private BigDecimal R38_AMOUNT;
		private String R39_PRODUCT;
		private BigDecimal R39_AMOUNT;
		private String R40_PRODUCT;
		private BigDecimal R40_AMOUNT;
		private String R41_PRODUCT;
		private BigDecimal R41_AMOUNT;
		private String R44_PRODUCT;
		private BigDecimal R44_AMOUNT;
		private String R45_PRODUCT;
		private BigDecimal R45_AMOUNT;
		private String R46_PRODUCT;
		private BigDecimal R46_AMOUNT;
		private String R50_PRODUCT;
		private BigDecimal R50_AMOUNT;
		private String R51_PRODUCT;
		private BigDecimal R51_AMOUNT;
		private String R52_PRODUCT;
		private BigDecimal R52_AMOUNT;
		private String R53_PRODUCT;
		private BigDecimal R53_AMOUNT;
		private String R54_PRODUCT;
		private BigDecimal R54_AMOUNT;
		private String R55_PRODUCT;
		private BigDecimal R55_AMOUNT;
		private String R58_PRODUCT;
		private BigDecimal R58_AMOUNT;
		private String R59_PRODUCT;
		private BigDecimal R59_AMOUNT;
		private String R60_PRODUCT;
		private BigDecimal R60_AMOUNT;

		private Date REPORT_DATE;
		private BigDecimal REPORT_VERSION;
		private String REPORT_FREQUENCY;
		private String REPORT_CODE;
		private String REPORT_DESC;
		private String ENTITY_FLG;
		private String MODIFY_FLG;
		private String DEL_FLG;

		public String getR10_PRODUCT() { return R10_PRODUCT; }
		public void setR10_PRODUCT(String r10_PRODUCT) { R10_PRODUCT = r10_PRODUCT; }
		public BigDecimal getR10_AMOUNT() { return R10_AMOUNT; }
		public void setR10_AMOUNT(BigDecimal r10_AMOUNT) { R10_AMOUNT = r10_AMOUNT; }
		public String getR11_PRODUCT() { return R11_PRODUCT; }
		public void setR11_PRODUCT(String r11_PRODUCT) { R11_PRODUCT = r11_PRODUCT; }
		public BigDecimal getR11_AMOUNT() { return R11_AMOUNT; }
		public void setR11_AMOUNT(BigDecimal r11_AMOUNT) { R11_AMOUNT = r11_AMOUNT; }
		public String getR12_PRODUCT() { return R12_PRODUCT; }
		public void setR12_PRODUCT(String r12_PRODUCT) { R12_PRODUCT = r12_PRODUCT; }
		public BigDecimal getR12_AMOUNT() { return R12_AMOUNT; }
		public void setR12_AMOUNT(BigDecimal r12_AMOUNT) { R12_AMOUNT = r12_AMOUNT; }
		public String getR13_PRODUCT() { return R13_PRODUCT; }
		public void setR13_PRODUCT(String r13_PRODUCT) { R13_PRODUCT = r13_PRODUCT; }
		public BigDecimal getR13_AMOUNT() { return R13_AMOUNT; }
		public void setR13_AMOUNT(BigDecimal r13_AMOUNT) { R13_AMOUNT = r13_AMOUNT; }
		public String getR14_PRODUCT() { return R14_PRODUCT; }
		public void setR14_PRODUCT(String r14_PRODUCT) { R14_PRODUCT = r14_PRODUCT; }
		public BigDecimal getR14_AMOUNT() { return R14_AMOUNT; }
		public void setR14_AMOUNT(BigDecimal r14_AMOUNT) { R14_AMOUNT = r14_AMOUNT; }
		public String getR15_PRODUCT() { return R15_PRODUCT; }
		public void setR15_PRODUCT(String r15_PRODUCT) { R15_PRODUCT = r15_PRODUCT; }
		public BigDecimal getR15_AMOUNT() { return R15_AMOUNT; }
		public void setR15_AMOUNT(BigDecimal r15_AMOUNT) { R15_AMOUNT = r15_AMOUNT; }
		public String getR16_PRODUCT() { return R16_PRODUCT; }
		public void setR16_PRODUCT(String r16_PRODUCT) { R16_PRODUCT = r16_PRODUCT; }
		public BigDecimal getR16_AMOUNT() { return R16_AMOUNT; }
		public void setR16_AMOUNT(BigDecimal r16_AMOUNT) { R16_AMOUNT = r16_AMOUNT; }
		public String getR17_PRODUCT() { return R17_PRODUCT; }
		public void setR17_PRODUCT(String r17_PRODUCT) { R17_PRODUCT = r17_PRODUCT; }
		public BigDecimal getR17_AMOUNT() { return R17_AMOUNT; }
		public void setR17_AMOUNT(BigDecimal r17_AMOUNT) { R17_AMOUNT = r17_AMOUNT; }
		public String getR18_PRODUCT() { return R18_PRODUCT; }
		public void setR18_PRODUCT(String r18_PRODUCT) { R18_PRODUCT = r18_PRODUCT; }
		public BigDecimal getR18_AMOUNT() { return R18_AMOUNT; }
		public void setR18_AMOUNT(BigDecimal r18_AMOUNT) { R18_AMOUNT = r18_AMOUNT; }
		public String getR19_PRODUCT() { return R19_PRODUCT; }
		public void setR19_PRODUCT(String r19_PRODUCT) { R19_PRODUCT = r19_PRODUCT; }
		public BigDecimal getR19_AMOUNT() { return R19_AMOUNT; }
		public void setR19_AMOUNT(BigDecimal r19_AMOUNT) { R19_AMOUNT = r19_AMOUNT; }
		public String getR20_PRODUCT() { return R20_PRODUCT; }
		public void setR20_PRODUCT(String r20_PRODUCT) { R20_PRODUCT = r20_PRODUCT; }
		public BigDecimal getR20_AMOUNT() { return R20_AMOUNT; }
		public void setR20_AMOUNT(BigDecimal r20_AMOUNT) { R20_AMOUNT = r20_AMOUNT; }
		public String getR24_PRODUCT() { return R24_PRODUCT; }
		public void setR24_PRODUCT(String r24_PRODUCT) { R24_PRODUCT = r24_PRODUCT; }
		public BigDecimal getR24_AMOUNT() { return R24_AMOUNT; }
		public void setR24_AMOUNT(BigDecimal r24_AMOUNT) { R24_AMOUNT = r24_AMOUNT; }
		public String getR25_PRODUCT() { return R25_PRODUCT; }
		public void setR25_PRODUCT(String r25_PRODUCT) { R25_PRODUCT = r25_PRODUCT; }
		public BigDecimal getR25_AMOUNT() { return R25_AMOUNT; }
		public void setR25_AMOUNT(BigDecimal r25_AMOUNT) { R25_AMOUNT = r25_AMOUNT; }
		public String getR26_PRODUCT() { return R26_PRODUCT; }
		public void setR26_PRODUCT(String r26_PRODUCT) { R26_PRODUCT = r26_PRODUCT; }
		public BigDecimal getR26_AMOUNT() { return R26_AMOUNT; }
		public void setR26_AMOUNT(BigDecimal r26_AMOUNT) { R26_AMOUNT = r26_AMOUNT; }
		public String getR27_PRODUCT() { return R27_PRODUCT; }
		public void setR27_PRODUCT(String r27_PRODUCT) { R27_PRODUCT = r27_PRODUCT; }
		public BigDecimal getR27_AMOUNT() { return R27_AMOUNT; }
		public void setR27_AMOUNT(BigDecimal r27_AMOUNT) { R27_AMOUNT = r27_AMOUNT; }
		public String getR28_PRODUCT() { return R28_PRODUCT; }
		public void setR28_PRODUCT(String r28_PRODUCT) { R28_PRODUCT = r28_PRODUCT; }
		public BigDecimal getR28_AMOUNT() { return R28_AMOUNT; }
		public void setR28_AMOUNT(BigDecimal r28_AMOUNT) { R28_AMOUNT = r28_AMOUNT; }
		public String getR29_PRODUCT() { return R29_PRODUCT; }
		public void setR29_PRODUCT(String r29_PRODUCT) { R29_PRODUCT = r29_PRODUCT; }
		public BigDecimal getR29_AMOUNT() { return R29_AMOUNT; }
		public void setR29_AMOUNT(BigDecimal r29_AMOUNT) { R29_AMOUNT = r29_AMOUNT; }
		public String getR36_PRODUCT() { return R36_PRODUCT; }
		public void setR36_PRODUCT(String r36_PRODUCT) { R36_PRODUCT = r36_PRODUCT; }
		public BigDecimal getR36_AMOUNT() { return R36_AMOUNT; }
		public void setR36_AMOUNT(BigDecimal r36_AMOUNT) { R36_AMOUNT = r36_AMOUNT; }
		public String getR37_PRODUCT() { return R37_PRODUCT; }
		public void setR37_PRODUCT(String r37_PRODUCT) { R37_PRODUCT = r37_PRODUCT; }
		public BigDecimal getR37_AMOUNT() { return R37_AMOUNT; }
		public void setR37_AMOUNT(BigDecimal r37_AMOUNT) { R37_AMOUNT = r37_AMOUNT; }
		public String getR38_PRODUCT() { return R38_PRODUCT; }
		public void setR38_PRODUCT(String r38_PRODUCT) { R38_PRODUCT = r38_PRODUCT; }
		public BigDecimal getR38_AMOUNT() { return R38_AMOUNT; }
		public void setR38_AMOUNT(BigDecimal r38_AMOUNT) { R38_AMOUNT = r38_AMOUNT; }
		public String getR39_PRODUCT() { return R39_PRODUCT; }
		public void setR39_PRODUCT(String r39_PRODUCT) { R39_PRODUCT = r39_PRODUCT; }
		public BigDecimal getR39_AMOUNT() { return R39_AMOUNT; }
		public void setR39_AMOUNT(BigDecimal r39_AMOUNT) { R39_AMOUNT = r39_AMOUNT; }
		public String getR40_PRODUCT() { return R40_PRODUCT; }
		public void setR40_PRODUCT(String r40_PRODUCT) { R40_PRODUCT = r40_PRODUCT; }
		public BigDecimal getR40_AMOUNT() { return R40_AMOUNT; }
		public void setR40_AMOUNT(BigDecimal r40_AMOUNT) { R40_AMOUNT = r40_AMOUNT; }
		public String getR41_PRODUCT() { return R41_PRODUCT; }
		public void setR41_PRODUCT(String r41_PRODUCT) { R41_PRODUCT = r41_PRODUCT; }
		public BigDecimal getR41_AMOUNT() { return R41_AMOUNT; }
		public void setR41_AMOUNT(BigDecimal r41_AMOUNT) { R41_AMOUNT = r41_AMOUNT; }
		public String getR44_PRODUCT() { return R44_PRODUCT; }
		public void setR44_PRODUCT(String r44_PRODUCT) { R44_PRODUCT = r44_PRODUCT; }
		public BigDecimal getR44_AMOUNT() { return R44_AMOUNT; }
		public void setR44_AMOUNT(BigDecimal r44_AMOUNT) { R44_AMOUNT = r44_AMOUNT; }
		public String getR45_PRODUCT() { return R45_PRODUCT; }
		public void setR45_PRODUCT(String r45_PRODUCT) { R45_PRODUCT = r45_PRODUCT; }
		public BigDecimal getR45_AMOUNT() { return R45_AMOUNT; }
		public void setR45_AMOUNT(BigDecimal r45_AMOUNT) { R45_AMOUNT = r45_AMOUNT; }
		public String getR46_PRODUCT() { return R46_PRODUCT; }
		public void setR46_PRODUCT(String r46_PRODUCT) { R46_PRODUCT = r46_PRODUCT; }
		public BigDecimal getR46_AMOUNT() { return R46_AMOUNT; }
		public void setR46_AMOUNT(BigDecimal r46_AMOUNT) { R46_AMOUNT = r46_AMOUNT; }
		public String getR50_PRODUCT() { return R50_PRODUCT; }
		public void setR50_PRODUCT(String r50_PRODUCT) { R50_PRODUCT = r50_PRODUCT; }
		public BigDecimal getR50_AMOUNT() { return R50_AMOUNT; }
		public void setR50_AMOUNT(BigDecimal r50_AMOUNT) { R50_AMOUNT = r50_AMOUNT; }
		public String getR51_PRODUCT() { return R51_PRODUCT; }
		public void setR51_PRODUCT(String r51_PRODUCT) { R51_PRODUCT = r51_PRODUCT; }
		public BigDecimal getR51_AMOUNT() { return R51_AMOUNT; }
		public void setR51_AMOUNT(BigDecimal r51_AMOUNT) { R51_AMOUNT = r51_AMOUNT; }
		public String getR52_PRODUCT() { return R52_PRODUCT; }
		public void setR52_PRODUCT(String r52_PRODUCT) { R52_PRODUCT = r52_PRODUCT; }
		public BigDecimal getR52_AMOUNT() { return R52_AMOUNT; }
		public void setR52_AMOUNT(BigDecimal r52_AMOUNT) { R52_AMOUNT = r52_AMOUNT; }
		public String getR53_PRODUCT() { return R53_PRODUCT; }
		public void setR53_PRODUCT(String r53_PRODUCT) { R53_PRODUCT = r53_PRODUCT; }
		public BigDecimal getR53_AMOUNT() { return R53_AMOUNT; }
		public void setR53_AMOUNT(BigDecimal r53_AMOUNT) { R53_AMOUNT = r53_AMOUNT; }
		public String getR54_PRODUCT() { return R54_PRODUCT; }
		public void setR54_PRODUCT(String r54_PRODUCT) { R54_PRODUCT = r54_PRODUCT; }
		public BigDecimal getR54_AMOUNT() { return R54_AMOUNT; }
		public void setR54_AMOUNT(BigDecimal r54_AMOUNT) { R54_AMOUNT = r54_AMOUNT; }
		public String getR55_PRODUCT() { return R55_PRODUCT; }
		public void setR55_PRODUCT(String r55_PRODUCT) { R55_PRODUCT = r55_PRODUCT; }
		public BigDecimal getR55_AMOUNT() { return R55_AMOUNT; }
		public void setR55_AMOUNT(BigDecimal r55_AMOUNT) { R55_AMOUNT = r55_AMOUNT; }
		public String getR58_PRODUCT() { return R58_PRODUCT; }
		public void setR58_PRODUCT(String r58_PRODUCT) { R58_PRODUCT = r58_PRODUCT; }
		public BigDecimal getR58_AMOUNT() { return R58_AMOUNT; }
		public void setR58_AMOUNT(BigDecimal r58_AMOUNT) { R58_AMOUNT = r58_AMOUNT; }
		public String getR59_PRODUCT() { return R59_PRODUCT; }
		public void setR59_PRODUCT(String r59_PRODUCT) { R59_PRODUCT = r59_PRODUCT; }
		public BigDecimal getR59_AMOUNT() { return R59_AMOUNT; }
		public void setR59_AMOUNT(BigDecimal r59_AMOUNT) { R59_AMOUNT = r59_AMOUNT; }
		public String getR60_PRODUCT() { return R60_PRODUCT; }
		public void setR60_PRODUCT(String r60_PRODUCT) { R60_PRODUCT = r60_PRODUCT; }
		public BigDecimal getR60_AMOUNT() { return R60_AMOUNT; }
		public void setR60_AMOUNT(BigDecimal r60_AMOUNT) { R60_AMOUNT = r60_AMOUNT; }
		public Date getREPORT_DATE() { return REPORT_DATE; }
		public void setREPORT_DATE(Date rEPORT_DATE) { REPORT_DATE = rEPORT_DATE; }
		public BigDecimal getREPORT_VERSION() { return REPORT_VERSION; }
		public void setREPORT_VERSION(BigDecimal rEPORT_VERSION) { REPORT_VERSION = rEPORT_VERSION; }
		public String getREPORT_FREQUENCY() { return REPORT_FREQUENCY; }
		public void setREPORT_FREQUENCY(String rEPORT_FREQUENCY) { REPORT_FREQUENCY = rEPORT_FREQUENCY; }
		public String getREPORT_CODE() { return REPORT_CODE; }
		public void setREPORT_CODE(String rEPORT_CODE) { REPORT_CODE = rEPORT_CODE; }
		public String getREPORT_DESC() { return REPORT_DESC; }
		public void setREPORT_DESC(String rEPORT_DESC) { REPORT_DESC = rEPORT_DESC; }
		public String getENTITY_FLG() { return ENTITY_FLG; }
		public void setENTITY_FLG(String eNTITY_FLG) { ENTITY_FLG = eNTITY_FLG; }
		public String getMODIFY_FLG() { return MODIFY_FLG; }
		public void setMODIFY_FLG(String mODIFY_FLG) { MODIFY_FLG = mODIFY_FLG; }
		public String getDEL_FLG() { return DEL_FLG; }
		public void setDEL_FLG(String dEL_FLG) { DEL_FLG = dEL_FLG; }
	}

	// =========================================================
	// Inner entity: M_CA3_Archival_Summary_Entity
	// =========================================================
	public static class M_CA3_Archival_Summary_Entity {
		private String R10_PRODUCT;
		private BigDecimal R10_AMOUNT;
		private String R11_PRODUCT;
		private BigDecimal R11_AMOUNT;
		private String R12_PRODUCT;
		private BigDecimal R12_AMOUNT;
		private String R13_PRODUCT;
		private BigDecimal R13_AMOUNT;
		private String R14_PRODUCT;
		private BigDecimal R14_AMOUNT;
		private String R15_PRODUCT;
		private BigDecimal R15_AMOUNT;
		private String R16_PRODUCT;
		private BigDecimal R16_AMOUNT;
		private String R17_PRODUCT;
		private BigDecimal R17_AMOUNT;
		private String R18_PRODUCT;
		private BigDecimal R18_AMOUNT;
		private String R19_PRODUCT;
		private BigDecimal R19_AMOUNT;
		private String R20_PRODUCT;
		private BigDecimal R20_AMOUNT;
		private String R24_PRODUCT;
		private BigDecimal R24_AMOUNT;
		private String R25_PRODUCT;
		private BigDecimal R25_AMOUNT;
		private String R26_PRODUCT;
		private BigDecimal R26_AMOUNT;
		private String R27_PRODUCT;
		private BigDecimal R27_AMOUNT;
		private String R28_PRODUCT;
		private BigDecimal R28_AMOUNT;
		private String R29_PRODUCT;
		private BigDecimal R29_AMOUNT;
		private String R36_PRODUCT;
		private BigDecimal R36_AMOUNT;
		private String R37_PRODUCT;
		private BigDecimal R37_AMOUNT;
		private String R38_PRODUCT;
		private BigDecimal R38_AMOUNT;
		private String R39_PRODUCT;
		private BigDecimal R39_AMOUNT;
		private String R40_PRODUCT;
		private BigDecimal R40_AMOUNT;
		private String R41_PRODUCT;
		private BigDecimal R41_AMOUNT;
		private String R44_PRODUCT;
		private BigDecimal R44_AMOUNT;
		private String R45_PRODUCT;
		private BigDecimal R45_AMOUNT;
		private String R46_PRODUCT;
		private BigDecimal R46_AMOUNT;
		private String R50_PRODUCT;
		private BigDecimal R50_AMOUNT;
		private String R51_PRODUCT;
		private BigDecimal R51_AMOUNT;
		private String R52_PRODUCT;
		private BigDecimal R52_AMOUNT;
		private String R53_PRODUCT;
		private BigDecimal R53_AMOUNT;
		private String R54_PRODUCT;
		private BigDecimal R54_AMOUNT;
		private String R55_PRODUCT;
		private BigDecimal R55_AMOUNT;
		private String R58_PRODUCT;
		private BigDecimal R58_AMOUNT;
		private String R59_PRODUCT;
		private BigDecimal R59_AMOUNT;
		private String R60_PRODUCT;
		private BigDecimal R60_AMOUNT;

		private Date reportDate;
		private BigDecimal reportVersion;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR10_PRODUCT() { return R10_PRODUCT; }
		public void setR10_PRODUCT(String r10_PRODUCT) { R10_PRODUCT = r10_PRODUCT; }
		public BigDecimal getR10_AMOUNT() { return R10_AMOUNT; }
		public void setR10_AMOUNT(BigDecimal r10_AMOUNT) { R10_AMOUNT = r10_AMOUNT; }
		public String getR11_PRODUCT() { return R11_PRODUCT; }
		public void setR11_PRODUCT(String r11_PRODUCT) { R11_PRODUCT = r11_PRODUCT; }
		public BigDecimal getR11_AMOUNT() { return R11_AMOUNT; }
		public void setR11_AMOUNT(BigDecimal r11_AMOUNT) { R11_AMOUNT = r11_AMOUNT; }
		public String getR12_PRODUCT() { return R12_PRODUCT; }
		public void setR12_PRODUCT(String r12_PRODUCT) { R12_PRODUCT = r12_PRODUCT; }
		public BigDecimal getR12_AMOUNT() { return R12_AMOUNT; }
		public void setR12_AMOUNT(BigDecimal r12_AMOUNT) { R12_AMOUNT = r12_AMOUNT; }
		public String getR13_PRODUCT() { return R13_PRODUCT; }
		public void setR13_PRODUCT(String r13_PRODUCT) { R13_PRODUCT = r13_PRODUCT; }
		public BigDecimal getR13_AMOUNT() { return R13_AMOUNT; }
		public void setR13_AMOUNT(BigDecimal r13_AMOUNT) { R13_AMOUNT = r13_AMOUNT; }
		public String getR14_PRODUCT() { return R14_PRODUCT; }
		public void setR14_PRODUCT(String r14_PRODUCT) { R14_PRODUCT = r14_PRODUCT; }
		public BigDecimal getR14_AMOUNT() { return R14_AMOUNT; }
		public void setR14_AMOUNT(BigDecimal r14_AMOUNT) { R14_AMOUNT = r14_AMOUNT; }
		public String getR15_PRODUCT() { return R15_PRODUCT; }
		public void setR15_PRODUCT(String r15_PRODUCT) { R15_PRODUCT = r15_PRODUCT; }
		public BigDecimal getR15_AMOUNT() { return R15_AMOUNT; }
		public void setR15_AMOUNT(BigDecimal r15_AMOUNT) { R15_AMOUNT = r15_AMOUNT; }
		public String getR16_PRODUCT() { return R16_PRODUCT; }
		public void setR16_PRODUCT(String r16_PRODUCT) { R16_PRODUCT = r16_PRODUCT; }
		public BigDecimal getR16_AMOUNT() { return R16_AMOUNT; }
		public void setR16_AMOUNT(BigDecimal r16_AMOUNT) { R16_AMOUNT = r16_AMOUNT; }
		public String getR17_PRODUCT() { return R17_PRODUCT; }
		public void setR17_PRODUCT(String r17_PRODUCT) { R17_PRODUCT = r17_PRODUCT; }
		public BigDecimal getR17_AMOUNT() { return R17_AMOUNT; }
		public void setR17_AMOUNT(BigDecimal r17_AMOUNT) { R17_AMOUNT = r17_AMOUNT; }
		public String getR18_PRODUCT() { return R18_PRODUCT; }
		public void setR18_PRODUCT(String r18_PRODUCT) { R18_PRODUCT = r18_PRODUCT; }
		public BigDecimal getR18_AMOUNT() { return R18_AMOUNT; }
		public void setR18_AMOUNT(BigDecimal r18_AMOUNT) { R18_AMOUNT = r18_AMOUNT; }
		public String getR19_PRODUCT() { return R19_PRODUCT; }
		public void setR19_PRODUCT(String r19_PRODUCT) { R19_PRODUCT = r19_PRODUCT; }
		public BigDecimal getR19_AMOUNT() { return R19_AMOUNT; }
		public void setR19_AMOUNT(BigDecimal r19_AMOUNT) { R19_AMOUNT = r19_AMOUNT; }
		public String getR20_PRODUCT() { return R20_PRODUCT; }
		public void setR20_PRODUCT(String r20_PRODUCT) { R20_PRODUCT = r20_PRODUCT; }
		public BigDecimal getR20_AMOUNT() { return R20_AMOUNT; }
		public void setR20_AMOUNT(BigDecimal r20_AMOUNT) { R20_AMOUNT = r20_AMOUNT; }
		public String getR24_PRODUCT() { return R24_PRODUCT; }
		public void setR24_PRODUCT(String r24_PRODUCT) { R24_PRODUCT = r24_PRODUCT; }
		public BigDecimal getR24_AMOUNT() { return R24_AMOUNT; }
		public void setR24_AMOUNT(BigDecimal r24_AMOUNT) { R24_AMOUNT = r24_AMOUNT; }
		public String getR25_PRODUCT() { return R25_PRODUCT; }
		public void setR25_PRODUCT(String r25_PRODUCT) { R25_PRODUCT = r25_PRODUCT; }
		public BigDecimal getR25_AMOUNT() { return R25_AMOUNT; }
		public void setR25_AMOUNT(BigDecimal r25_AMOUNT) { R25_AMOUNT = r25_AMOUNT; }
		public String getR26_PRODUCT() { return R26_PRODUCT; }
		public void setR26_PRODUCT(String r26_PRODUCT) { R26_PRODUCT = r26_PRODUCT; }
		public BigDecimal getR26_AMOUNT() { return R26_AMOUNT; }
		public void setR26_AMOUNT(BigDecimal r26_AMOUNT) { R26_AMOUNT = r26_AMOUNT; }
		public String getR27_PRODUCT() { return R27_PRODUCT; }
		public void setR27_PRODUCT(String r27_PRODUCT) { R27_PRODUCT = r27_PRODUCT; }
		public BigDecimal getR27_AMOUNT() { return R27_AMOUNT; }
		public void setR27_AMOUNT(BigDecimal r27_AMOUNT) { R27_AMOUNT = r27_AMOUNT; }
		public String getR28_PRODUCT() { return R28_PRODUCT; }
		public void setR28_PRODUCT(String r28_PRODUCT) { R28_PRODUCT = r28_PRODUCT; }
		public BigDecimal getR28_AMOUNT() { return R28_AMOUNT; }
		public void setR28_AMOUNT(BigDecimal r28_AMOUNT) { R28_AMOUNT = r28_AMOUNT; }
		public String getR29_PRODUCT() { return R29_PRODUCT; }
		public void setR29_PRODUCT(String r29_PRODUCT) { R29_PRODUCT = r29_PRODUCT; }
		public BigDecimal getR29_AMOUNT() { return R29_AMOUNT; }
		public void setR29_AMOUNT(BigDecimal r29_AMOUNT) { R29_AMOUNT = r29_AMOUNT; }
		public String getR36_PRODUCT() { return R36_PRODUCT; }
		public void setR36_PRODUCT(String r36_PRODUCT) { R36_PRODUCT = r36_PRODUCT; }
		public BigDecimal getR36_AMOUNT() { return R36_AMOUNT; }
		public void setR36_AMOUNT(BigDecimal r36_AMOUNT) { R36_AMOUNT = r36_AMOUNT; }
		public String getR37_PRODUCT() { return R37_PRODUCT; }
		public void setR37_PRODUCT(String r37_PRODUCT) { R37_PRODUCT = r37_PRODUCT; }
		public BigDecimal getR37_AMOUNT() { return R37_AMOUNT; }
		public void setR37_AMOUNT(BigDecimal r37_AMOUNT) { R37_AMOUNT = r37_AMOUNT; }
		public String getR38_PRODUCT() { return R38_PRODUCT; }
		public void setR38_PRODUCT(String r38_PRODUCT) { R38_PRODUCT = r38_PRODUCT; }
		public BigDecimal getR38_AMOUNT() { return R38_AMOUNT; }
		public void setR38_AMOUNT(BigDecimal r38_AMOUNT) { R38_AMOUNT = r38_AMOUNT; }
		public String getR39_PRODUCT() { return R39_PRODUCT; }
		public void setR39_PRODUCT(String r39_PRODUCT) { R39_PRODUCT = r39_PRODUCT; }
		public BigDecimal getR39_AMOUNT() { return R39_AMOUNT; }
		public void setR39_AMOUNT(BigDecimal r39_AMOUNT) { R39_AMOUNT = r39_AMOUNT; }
		public String getR40_PRODUCT() { return R40_PRODUCT; }
		public void setR40_PRODUCT(String r40_PRODUCT) { R40_PRODUCT = r40_PRODUCT; }
		public BigDecimal getR40_AMOUNT() { return R40_AMOUNT; }
		public void setR40_AMOUNT(BigDecimal r40_AMOUNT) { R40_AMOUNT = r40_AMOUNT; }
		public String getR41_PRODUCT() { return R41_PRODUCT; }
		public void setR41_PRODUCT(String r41_PRODUCT) { R41_PRODUCT = r41_PRODUCT; }
		public BigDecimal getR41_AMOUNT() { return R41_AMOUNT; }
		public void setR41_AMOUNT(BigDecimal r41_AMOUNT) { R41_AMOUNT = r41_AMOUNT; }
		public String getR44_PRODUCT() { return R44_PRODUCT; }
		public void setR44_PRODUCT(String r44_PRODUCT) { R44_PRODUCT = r44_PRODUCT; }
		public BigDecimal getR44_AMOUNT() { return R44_AMOUNT; }
		public void setR44_AMOUNT(BigDecimal r44_AMOUNT) { R44_AMOUNT = r44_AMOUNT; }
		public String getR45_PRODUCT() { return R45_PRODUCT; }
		public void setR45_PRODUCT(String r45_PRODUCT) { R45_PRODUCT = r45_PRODUCT; }
		public BigDecimal getR45_AMOUNT() { return R45_AMOUNT; }
		public void setR45_AMOUNT(BigDecimal r45_AMOUNT) { R45_AMOUNT = r45_AMOUNT; }
		public String getR46_PRODUCT() { return R46_PRODUCT; }
		public void setR46_PRODUCT(String r46_PRODUCT) { R46_PRODUCT = r46_PRODUCT; }
		public BigDecimal getR46_AMOUNT() { return R46_AMOUNT; }
		public void setR46_AMOUNT(BigDecimal r46_AMOUNT) { R46_AMOUNT = r46_AMOUNT; }
		public String getR50_PRODUCT() { return R50_PRODUCT; }
		public void setR50_PRODUCT(String r50_PRODUCT) { R50_PRODUCT = r50_PRODUCT; }
		public BigDecimal getR50_AMOUNT() { return R50_AMOUNT; }
		public void setR50_AMOUNT(BigDecimal r50_AMOUNT) { R50_AMOUNT = r50_AMOUNT; }
		public String getR51_PRODUCT() { return R51_PRODUCT; }
		public void setR51_PRODUCT(String r51_PRODUCT) { R51_PRODUCT = r51_PRODUCT; }
		public BigDecimal getR51_AMOUNT() { return R51_AMOUNT; }
		public void setR51_AMOUNT(BigDecimal r51_AMOUNT) { R51_AMOUNT = r51_AMOUNT; }
		public String getR52_PRODUCT() { return R52_PRODUCT; }
		public void setR52_PRODUCT(String r52_PRODUCT) { R52_PRODUCT = r52_PRODUCT; }
		public BigDecimal getR52_AMOUNT() { return R52_AMOUNT; }
		public void setR52_AMOUNT(BigDecimal r52_AMOUNT) { R52_AMOUNT = r52_AMOUNT; }
		public String getR53_PRODUCT() { return R53_PRODUCT; }
		public void setR53_PRODUCT(String r53_PRODUCT) { R53_PRODUCT = r53_PRODUCT; }
		public BigDecimal getR53_AMOUNT() { return R53_AMOUNT; }
		public void setR53_AMOUNT(BigDecimal r53_AMOUNT) { R53_AMOUNT = r53_AMOUNT; }
		public String getR54_PRODUCT() { return R54_PRODUCT; }
		public void setR54_PRODUCT(String r54_PRODUCT) { R54_PRODUCT = r54_PRODUCT; }
		public BigDecimal getR54_AMOUNT() { return R54_AMOUNT; }
		public void setR54_AMOUNT(BigDecimal r54_AMOUNT) { R54_AMOUNT = r54_AMOUNT; }
		public String getR55_PRODUCT() { return R55_PRODUCT; }
		public void setR55_PRODUCT(String r55_PRODUCT) { R55_PRODUCT = r55_PRODUCT; }
		public BigDecimal getR55_AMOUNT() { return R55_AMOUNT; }
		public void setR55_AMOUNT(BigDecimal r55_AMOUNT) { R55_AMOUNT = r55_AMOUNT; }
		public String getR58_PRODUCT() { return R58_PRODUCT; }
		public void setR58_PRODUCT(String r58_PRODUCT) { R58_PRODUCT = r58_PRODUCT; }
		public BigDecimal getR58_AMOUNT() { return R58_AMOUNT; }
		public void setR58_AMOUNT(BigDecimal r58_AMOUNT) { R58_AMOUNT = r58_AMOUNT; }
		public String getR59_PRODUCT() { return R59_PRODUCT; }
		public void setR59_PRODUCT(String r59_PRODUCT) { R59_PRODUCT = r59_PRODUCT; }
		public BigDecimal getR59_AMOUNT() { return R59_AMOUNT; }
		public void setR59_AMOUNT(BigDecimal r59_AMOUNT) { R59_AMOUNT = r59_AMOUNT; }
		public String getR60_PRODUCT() { return R60_PRODUCT; }
		public void setR60_PRODUCT(String r60_PRODUCT) { R60_PRODUCT = r60_PRODUCT; }
		public BigDecimal getR60_AMOUNT() { return R60_AMOUNT; }
		public void setR60_AMOUNT(BigDecimal r60_AMOUNT) { R60_AMOUNT = r60_AMOUNT; }
		public Date getReportDate() { return reportDate; }
		public void setReportDate(Date reportDate) { this.reportDate = reportDate; }
		public BigDecimal getReportVersion() { return reportVersion; }
		public void setReportVersion(BigDecimal reportVersion) { this.reportVersion = reportVersion; }
		public Date getReportResubDate() { return reportResubDate; }
		public void setReportResubDate(Date reportResubDate) { this.reportResubDate = reportResubDate; }
		public String getReport_frequency() { return report_frequency; }
		public void setReport_frequency(String report_frequency) { this.report_frequency = report_frequency; }
		public String getReport_code() { return report_code; }
		public void setReport_code(String report_code) { this.report_code = report_code; }
		public String getReport_desc() { return report_desc; }
		public void setReport_desc(String report_desc) { this.report_desc = report_desc; }
		public String getEntity_flg() { return entity_flg; }
		public void setEntity_flg(String entity_flg) { this.entity_flg = entity_flg; }
		public String getModify_flg() { return modify_flg; }
		public void setModify_flg(String modify_flg) { this.modify_flg = modify_flg; }
		public String getDel_flg() { return del_flg; }
		public void setDel_flg(String del_flg) { this.del_flg = del_flg; }
	}

	// =========================================================
	// Inner entity: M_CA3_Archival_Detail_Entity
	// =========================================================
	public static class M_CA3_Archival_Detail_Entity {
		private String R10_PRODUCT;
		private BigDecimal R10_AMOUNT;
		private String R11_PRODUCT;
		private BigDecimal R11_AMOUNT;
		private String R12_PRODUCT;
		private BigDecimal R12_AMOUNT;
		private String R13_PRODUCT;
		private BigDecimal R13_AMOUNT;
		private String R14_PRODUCT;
		private BigDecimal R14_AMOUNT;
		private String R15_PRODUCT;
		private BigDecimal R15_AMOUNT;
		private String R16_PRODUCT;
		private BigDecimal R16_AMOUNT;
		private String R17_PRODUCT;
		private BigDecimal R17_AMOUNT;
		private String R18_PRODUCT;
		private BigDecimal R18_AMOUNT;
		private String R19_PRODUCT;
		private BigDecimal R19_AMOUNT;
		private String R20_PRODUCT;
		private BigDecimal R20_AMOUNT;
		private String R24_PRODUCT;
		private BigDecimal R24_AMOUNT;
		private String R25_PRODUCT;
		private BigDecimal R25_AMOUNT;
		private String R26_PRODUCT;
		private BigDecimal R26_AMOUNT;
		private String R27_PRODUCT;
		private BigDecimal R27_AMOUNT;
		private String R28_PRODUCT;
		private BigDecimal R28_AMOUNT;
		private String R29_PRODUCT;
		private BigDecimal R29_AMOUNT;
		private String R36_PRODUCT;
		private BigDecimal R36_AMOUNT;
		private String R37_PRODUCT;
		private BigDecimal R37_AMOUNT;
		private String R38_PRODUCT;
		private BigDecimal R38_AMOUNT;
		private String R39_PRODUCT;
		private BigDecimal R39_AMOUNT;
		private String R40_PRODUCT;
		private BigDecimal R40_AMOUNT;
		private String R41_PRODUCT;
		private BigDecimal R41_AMOUNT;
		private String R44_PRODUCT;
		private BigDecimal R44_AMOUNT;
		private String R45_PRODUCT;
		private BigDecimal R45_AMOUNT;
		private String R46_PRODUCT;
		private BigDecimal R46_AMOUNT;
		private String R50_PRODUCT;
		private BigDecimal R50_AMOUNT;
		private String R51_PRODUCT;
		private BigDecimal R51_AMOUNT;
		private String R52_PRODUCT;
		private BigDecimal R52_AMOUNT;
		private String R53_PRODUCT;
		private BigDecimal R53_AMOUNT;
		private String R54_PRODUCT;
		private BigDecimal R54_AMOUNT;
		private String R55_PRODUCT;
		private BigDecimal R55_AMOUNT;
		private String R58_PRODUCT;
		private BigDecimal R58_AMOUNT;
		private String R59_PRODUCT;
		private BigDecimal R59_AMOUNT;
		private String R60_PRODUCT;
		private BigDecimal R60_AMOUNT;

		private Date reportDate;
		private BigDecimal reportVersion;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR10_PRODUCT() { return R10_PRODUCT; }
		public void setR10_PRODUCT(String r10_PRODUCT) { R10_PRODUCT = r10_PRODUCT; }
		public BigDecimal getR10_AMOUNT() { return R10_AMOUNT; }
		public void setR10_AMOUNT(BigDecimal r10_AMOUNT) { R10_AMOUNT = r10_AMOUNT; }
		public String getR11_PRODUCT() { return R11_PRODUCT; }
		public void setR11_PRODUCT(String r11_PRODUCT) { R11_PRODUCT = r11_PRODUCT; }
		public BigDecimal getR11_AMOUNT() { return R11_AMOUNT; }
		public void setR11_AMOUNT(BigDecimal r11_AMOUNT) { R11_AMOUNT = r11_AMOUNT; }
		public String getR12_PRODUCT() { return R12_PRODUCT; }
		public void setR12_PRODUCT(String r12_PRODUCT) { R12_PRODUCT = r12_PRODUCT; }
		public BigDecimal getR12_AMOUNT() { return R12_AMOUNT; }
		public void setR12_AMOUNT(BigDecimal r12_AMOUNT) { R12_AMOUNT = r12_AMOUNT; }
		public String getR13_PRODUCT() { return R13_PRODUCT; }
		public void setR13_PRODUCT(String r13_PRODUCT) { R13_PRODUCT = r13_PRODUCT; }
		public BigDecimal getR13_AMOUNT() { return R13_AMOUNT; }
		public void setR13_AMOUNT(BigDecimal r13_AMOUNT) { R13_AMOUNT = r13_AMOUNT; }
		public String getR14_PRODUCT() { return R14_PRODUCT; }
		public void setR14_PRODUCT(String r14_PRODUCT) { R14_PRODUCT = r14_PRODUCT; }
		public BigDecimal getR14_AMOUNT() { return R14_AMOUNT; }
		public void setR14_AMOUNT(BigDecimal r14_AMOUNT) { R14_AMOUNT = r14_AMOUNT; }
		public String getR15_PRODUCT() { return R15_PRODUCT; }
		public void setR15_PRODUCT(String r15_PRODUCT) { R15_PRODUCT = r15_PRODUCT; }
		public BigDecimal getR15_AMOUNT() { return R15_AMOUNT; }
		public void setR15_AMOUNT(BigDecimal r15_AMOUNT) { R15_AMOUNT = r15_AMOUNT; }
		public String getR16_PRODUCT() { return R16_PRODUCT; }
		public void setR16_PRODUCT(String r16_PRODUCT) { R16_PRODUCT = r16_PRODUCT; }
		public BigDecimal getR16_AMOUNT() { return R16_AMOUNT; }
		public void setR16_AMOUNT(BigDecimal r16_AMOUNT) { R16_AMOUNT = r16_AMOUNT; }
		public String getR17_PRODUCT() { return R17_PRODUCT; }
		public void setR17_PRODUCT(String r17_PRODUCT) { R17_PRODUCT = r17_PRODUCT; }
		public BigDecimal getR17_AMOUNT() { return R17_AMOUNT; }
		public void setR17_AMOUNT(BigDecimal r17_AMOUNT) { R17_AMOUNT = r17_AMOUNT; }
		public String getR18_PRODUCT() { return R18_PRODUCT; }
		public void setR18_PRODUCT(String r18_PRODUCT) { R18_PRODUCT = r18_PRODUCT; }
		public BigDecimal getR18_AMOUNT() { return R18_AMOUNT; }
		public void setR18_AMOUNT(BigDecimal r18_AMOUNT) { R18_AMOUNT = r18_AMOUNT; }
		public String getR19_PRODUCT() { return R19_PRODUCT; }
		public void setR19_PRODUCT(String r19_PRODUCT) { R19_PRODUCT = r19_PRODUCT; }
		public BigDecimal getR19_AMOUNT() { return R19_AMOUNT; }
		public void setR19_AMOUNT(BigDecimal r19_AMOUNT) { R19_AMOUNT = r19_AMOUNT; }
		public String getR20_PRODUCT() { return R20_PRODUCT; }
		public void setR20_PRODUCT(String r20_PRODUCT) { R20_PRODUCT = r20_PRODUCT; }
		public BigDecimal getR20_AMOUNT() { return R20_AMOUNT; }
		public void setR20_AMOUNT(BigDecimal r20_AMOUNT) { R20_AMOUNT = r20_AMOUNT; }
		public String getR24_PRODUCT() { return R24_PRODUCT; }
		public void setR24_PRODUCT(String r24_PRODUCT) { R24_PRODUCT = r24_PRODUCT; }
		public BigDecimal getR24_AMOUNT() { return R24_AMOUNT; }
		public void setR24_AMOUNT(BigDecimal r24_AMOUNT) { R24_AMOUNT = r24_AMOUNT; }
		public String getR25_PRODUCT() { return R25_PRODUCT; }
		public void setR25_PRODUCT(String r25_PRODUCT) { R25_PRODUCT = r25_PRODUCT; }
		public BigDecimal getR25_AMOUNT() { return R25_AMOUNT; }
		public void setR25_AMOUNT(BigDecimal r25_AMOUNT) { R25_AMOUNT = r25_AMOUNT; }
		public String getR26_PRODUCT() { return R26_PRODUCT; }
		public void setR26_PRODUCT(String r26_PRODUCT) { R26_PRODUCT = r26_PRODUCT; }
		public BigDecimal getR26_AMOUNT() { return R26_AMOUNT; }
		public void setR26_AMOUNT(BigDecimal r26_AMOUNT) { R26_AMOUNT = r26_AMOUNT; }
		public String getR27_PRODUCT() { return R27_PRODUCT; }
		public void setR27_PRODUCT(String r27_PRODUCT) { R27_PRODUCT = r27_PRODUCT; }
		public BigDecimal getR27_AMOUNT() { return R27_AMOUNT; }
		public void setR27_AMOUNT(BigDecimal r27_AMOUNT) { R27_AMOUNT = r27_AMOUNT; }
		public String getR28_PRODUCT() { return R28_PRODUCT; }
		public void setR28_PRODUCT(String r28_PRODUCT) { R28_PRODUCT = r28_PRODUCT; }
		public BigDecimal getR28_AMOUNT() { return R28_AMOUNT; }
		public void setR28_AMOUNT(BigDecimal r28_AMOUNT) { R28_AMOUNT = r28_AMOUNT; }
		public String getR29_PRODUCT() { return R29_PRODUCT; }
		public void setR29_PRODUCT(String r29_PRODUCT) { R29_PRODUCT = r29_PRODUCT; }
		public BigDecimal getR29_AMOUNT() { return R29_AMOUNT; }
		public void setR29_AMOUNT(BigDecimal r29_AMOUNT) { R29_AMOUNT = r29_AMOUNT; }
		public String getR36_PRODUCT() { return R36_PRODUCT; }
		public void setR36_PRODUCT(String r36_PRODUCT) { R36_PRODUCT = r36_PRODUCT; }
		public BigDecimal getR36_AMOUNT() { return R36_AMOUNT; }
		public void setR36_AMOUNT(BigDecimal r36_AMOUNT) { R36_AMOUNT = r36_AMOUNT; }
		public String getR37_PRODUCT() { return R37_PRODUCT; }
		public void setR37_PRODUCT(String r37_PRODUCT) { R37_PRODUCT = r37_PRODUCT; }
		public BigDecimal getR37_AMOUNT() { return R37_AMOUNT; }
		public void setR37_AMOUNT(BigDecimal r37_AMOUNT) { R37_AMOUNT = r37_AMOUNT; }
		public String getR38_PRODUCT() { return R38_PRODUCT; }
		public void setR38_PRODUCT(String r38_PRODUCT) { R38_PRODUCT = r38_PRODUCT; }
		public BigDecimal getR38_AMOUNT() { return R38_AMOUNT; }
		public void setR38_AMOUNT(BigDecimal r38_AMOUNT) { R38_AMOUNT = r38_AMOUNT; }
		public String getR39_PRODUCT() { return R39_PRODUCT; }
		public void setR39_PRODUCT(String r39_PRODUCT) { R39_PRODUCT = r39_PRODUCT; }
		public BigDecimal getR39_AMOUNT() { return R39_AMOUNT; }
		public void setR39_AMOUNT(BigDecimal r39_AMOUNT) { R39_AMOUNT = r39_AMOUNT; }
		public String getR40_PRODUCT() { return R40_PRODUCT; }
		public void setR40_PRODUCT(String r40_PRODUCT) { R40_PRODUCT = r40_PRODUCT; }
		public BigDecimal getR40_AMOUNT() { return R40_AMOUNT; }
		public void setR40_AMOUNT(BigDecimal r40_AMOUNT) { R40_AMOUNT = r40_AMOUNT; }
		public String getR41_PRODUCT() { return R41_PRODUCT; }
		public void setR41_PRODUCT(String r41_PRODUCT) { R41_PRODUCT = r41_PRODUCT; }
		public BigDecimal getR41_AMOUNT() { return R41_AMOUNT; }
		public void setR41_AMOUNT(BigDecimal r41_AMOUNT) { R41_AMOUNT = r41_AMOUNT; }
		public String getR44_PRODUCT() { return R44_PRODUCT; }
		public void setR44_PRODUCT(String r44_PRODUCT) { R44_PRODUCT = r44_PRODUCT; }
		public BigDecimal getR44_AMOUNT() { return R44_AMOUNT; }
		public void setR44_AMOUNT(BigDecimal r44_AMOUNT) { R44_AMOUNT = r44_AMOUNT; }
		public String getR45_PRODUCT() { return R45_PRODUCT; }
		public void setR45_PRODUCT(String r45_PRODUCT) { R45_PRODUCT = r45_PRODUCT; }
		public BigDecimal getR45_AMOUNT() { return R45_AMOUNT; }
		public void setR45_AMOUNT(BigDecimal r45_AMOUNT) { R45_AMOUNT = r45_AMOUNT; }
		public String getR46_PRODUCT() { return R46_PRODUCT; }
		public void setR46_PRODUCT(String r46_PRODUCT) { R46_PRODUCT = r46_PRODUCT; }
		public BigDecimal getR46_AMOUNT() { return R46_AMOUNT; }
		public void setR46_AMOUNT(BigDecimal r46_AMOUNT) { R46_AMOUNT = r46_AMOUNT; }
		public String getR50_PRODUCT() { return R50_PRODUCT; }
		public void setR50_PRODUCT(String r50_PRODUCT) { R50_PRODUCT = r50_PRODUCT; }
		public BigDecimal getR50_AMOUNT() { return R50_AMOUNT; }
		public void setR50_AMOUNT(BigDecimal r50_AMOUNT) { R50_AMOUNT = r50_AMOUNT; }
		public String getR51_PRODUCT() { return R51_PRODUCT; }
		public void setR51_PRODUCT(String r51_PRODUCT) { R51_PRODUCT = r51_PRODUCT; }
		public BigDecimal getR51_AMOUNT() { return R51_AMOUNT; }
		public void setR51_AMOUNT(BigDecimal r51_AMOUNT) { R51_AMOUNT = r51_AMOUNT; }
		public String getR52_PRODUCT() { return R52_PRODUCT; }
		public void setR52_PRODUCT(String r52_PRODUCT) { R52_PRODUCT = r52_PRODUCT; }
		public BigDecimal getR52_AMOUNT() { return R52_AMOUNT; }
		public void setR52_AMOUNT(BigDecimal r52_AMOUNT) { R52_AMOUNT = r52_AMOUNT; }
		public String getR53_PRODUCT() { return R53_PRODUCT; }
		public void setR53_PRODUCT(String r53_PRODUCT) { R53_PRODUCT = r53_PRODUCT; }
		public BigDecimal getR53_AMOUNT() { return R53_AMOUNT; }
		public void setR53_AMOUNT(BigDecimal r53_AMOUNT) { R53_AMOUNT = r53_AMOUNT; }
		public String getR54_PRODUCT() { return R54_PRODUCT; }
		public void setR54_PRODUCT(String r54_PRODUCT) { R54_PRODUCT = r54_PRODUCT; }
		public BigDecimal getR54_AMOUNT() { return R54_AMOUNT; }
		public void setR54_AMOUNT(BigDecimal r54_AMOUNT) { R54_AMOUNT = r54_AMOUNT; }
		public String getR55_PRODUCT() { return R55_PRODUCT; }
		public void setR55_PRODUCT(String r55_PRODUCT) { R55_PRODUCT = r55_PRODUCT; }
		public BigDecimal getR55_AMOUNT() { return R55_AMOUNT; }
		public void setR55_AMOUNT(BigDecimal r55_AMOUNT) { R55_AMOUNT = r55_AMOUNT; }
		public String getR58_PRODUCT() { return R58_PRODUCT; }
		public void setR58_PRODUCT(String r58_PRODUCT) { R58_PRODUCT = r58_PRODUCT; }
		public BigDecimal getR58_AMOUNT() { return R58_AMOUNT; }
		public void setR58_AMOUNT(BigDecimal r58_AMOUNT) { R58_AMOUNT = r58_AMOUNT; }
		public String getR59_PRODUCT() { return R59_PRODUCT; }
		public void setR59_PRODUCT(String r59_PRODUCT) { R59_PRODUCT = r59_PRODUCT; }
		public BigDecimal getR59_AMOUNT() { return R59_AMOUNT; }
		public void setR59_AMOUNT(BigDecimal r59_AMOUNT) { R59_AMOUNT = r59_AMOUNT; }
		public String getR60_PRODUCT() { return R60_PRODUCT; }
		public void setR60_PRODUCT(String r60_PRODUCT) { R60_PRODUCT = r60_PRODUCT; }
		public BigDecimal getR60_AMOUNT() { return R60_AMOUNT; }
		public void setR60_AMOUNT(BigDecimal r60_AMOUNT) { R60_AMOUNT = r60_AMOUNT; }
		public Date getReportDate() { return reportDate; }
		public void setReportDate(Date reportDate) { this.reportDate = reportDate; }
		public BigDecimal getReportVersion() { return reportVersion; }
		public void setReportVersion(BigDecimal reportVersion) { this.reportVersion = reportVersion; }
		public Date getReportResubDate() { return reportResubDate; }
		public void setReportResubDate(Date reportResubDate) { this.reportResubDate = reportResubDate; }
		public String getReport_frequency() { return report_frequency; }
		public void setReport_frequency(String report_frequency) { this.report_frequency = report_frequency; }
		public String getReport_code() { return report_code; }
		public void setReport_code(String report_code) { this.report_code = report_code; }
		public String getReport_desc() { return report_desc; }
		public void setReport_desc(String report_desc) { this.report_desc = report_desc; }
		public String getEntity_flg() { return entity_flg; }
		public void setEntity_flg(String entity_flg) { this.entity_flg = entity_flg; }
		public String getModify_flg() { return modify_flg; }
		public void setModify_flg(String modify_flg) { this.modify_flg = modify_flg; }
		public String getDel_flg() { return del_flg; }
		public void setDel_flg(String del_flg) { this.del_flg = del_flg; }
	}

	// =========================================================
	// Inner entity: M_CA3_Resub_Summary_Entity
	// =========================================================
	public static class M_CA3_Resub_Summary_Entity {
		private String R10_PRODUCT;
		private BigDecimal R10_AMOUNT;
		private String R11_PRODUCT;
		private BigDecimal R11_AMOUNT;
		private String R12_PRODUCT;
		private BigDecimal R12_AMOUNT;
		private String R13_PRODUCT;
		private BigDecimal R13_AMOUNT;
		private String R14_PRODUCT;
		private BigDecimal R14_AMOUNT;
		private String R15_PRODUCT;
		private BigDecimal R15_AMOUNT;
		private String R16_PRODUCT;
		private BigDecimal R16_AMOUNT;
		private String R17_PRODUCT;
		private BigDecimal R17_AMOUNT;
		private String R18_PRODUCT;
		private BigDecimal R18_AMOUNT;
		private String R19_PRODUCT;
		private BigDecimal R19_AMOUNT;
		private String R20_PRODUCT;
		private BigDecimal R20_AMOUNT;
		private String R24_PRODUCT;
		private BigDecimal R24_AMOUNT;
		private String R25_PRODUCT;
		private BigDecimal R25_AMOUNT;
		private String R26_PRODUCT;
		private BigDecimal R26_AMOUNT;
		private String R27_PRODUCT;
		private BigDecimal R27_AMOUNT;
		private String R28_PRODUCT;
		private BigDecimal R28_AMOUNT;
		private String R29_PRODUCT;
		private BigDecimal R29_AMOUNT;
		private String R36_PRODUCT;
		private BigDecimal R36_AMOUNT;
		private String R37_PRODUCT;
		private BigDecimal R37_AMOUNT;
		private String R38_PRODUCT;
		private BigDecimal R38_AMOUNT;
		private String R39_PRODUCT;
		private BigDecimal R39_AMOUNT;
		private String R40_PRODUCT;
		private BigDecimal R40_AMOUNT;
		private String R41_PRODUCT;
		private BigDecimal R41_AMOUNT;
		private String R44_PRODUCT;
		private BigDecimal R44_AMOUNT;
		private String R45_PRODUCT;
		private BigDecimal R45_AMOUNT;
		private String R46_PRODUCT;
		private BigDecimal R46_AMOUNT;
		private String R50_PRODUCT;
		private BigDecimal R50_AMOUNT;
		private String R51_PRODUCT;
		private BigDecimal R51_AMOUNT;
		private String R52_PRODUCT;
		private BigDecimal R52_AMOUNT;
		private String R53_PRODUCT;
		private BigDecimal R53_AMOUNT;
		private String R54_PRODUCT;
		private BigDecimal R54_AMOUNT;
		private String R55_PRODUCT;
		private BigDecimal R55_AMOUNT;
		private String R58_PRODUCT;
		private BigDecimal R58_AMOUNT;
		private String R59_PRODUCT;
		private BigDecimal R59_AMOUNT;
		private String R60_PRODUCT;
		private BigDecimal R60_AMOUNT;

		private Date reportDate;
		private BigDecimal reportVersion;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR10_PRODUCT() { return R10_PRODUCT; }
		public void setR10_PRODUCT(String r10_PRODUCT) { R10_PRODUCT = r10_PRODUCT; }
		public BigDecimal getR10_AMOUNT() { return R10_AMOUNT; }
		public void setR10_AMOUNT(BigDecimal r10_AMOUNT) { R10_AMOUNT = r10_AMOUNT; }
		public String getR11_PRODUCT() { return R11_PRODUCT; }
		public void setR11_PRODUCT(String r11_PRODUCT) { R11_PRODUCT = r11_PRODUCT; }
		public BigDecimal getR11_AMOUNT() { return R11_AMOUNT; }
		public void setR11_AMOUNT(BigDecimal r11_AMOUNT) { R11_AMOUNT = r11_AMOUNT; }
		public String getR12_PRODUCT() { return R12_PRODUCT; }
		public void setR12_PRODUCT(String r12_PRODUCT) { R12_PRODUCT = r12_PRODUCT; }
		public BigDecimal getR12_AMOUNT() { return R12_AMOUNT; }
		public void setR12_AMOUNT(BigDecimal r12_AMOUNT) { R12_AMOUNT = r12_AMOUNT; }
		public String getR13_PRODUCT() { return R13_PRODUCT; }
		public void setR13_PRODUCT(String r13_PRODUCT) { R13_PRODUCT = r13_PRODUCT; }
		public BigDecimal getR13_AMOUNT() { return R13_AMOUNT; }
		public void setR13_AMOUNT(BigDecimal r13_AMOUNT) { R13_AMOUNT = r13_AMOUNT; }
		public String getR14_PRODUCT() { return R14_PRODUCT; }
		public void setR14_PRODUCT(String r14_PRODUCT) { R14_PRODUCT = r14_PRODUCT; }
		public BigDecimal getR14_AMOUNT() { return R14_AMOUNT; }
		public void setR14_AMOUNT(BigDecimal r14_AMOUNT) { R14_AMOUNT = r14_AMOUNT; }
		public String getR15_PRODUCT() { return R15_PRODUCT; }
		public void setR15_PRODUCT(String r15_PRODUCT) { R15_PRODUCT = r15_PRODUCT; }
		public BigDecimal getR15_AMOUNT() { return R15_AMOUNT; }
		public void setR15_AMOUNT(BigDecimal r15_AMOUNT) { R15_AMOUNT = r15_AMOUNT; }
		public String getR16_PRODUCT() { return R16_PRODUCT; }
		public void setR16_PRODUCT(String r16_PRODUCT) { R16_PRODUCT = r16_PRODUCT; }
		public BigDecimal getR16_AMOUNT() { return R16_AMOUNT; }
		public void setR16_AMOUNT(BigDecimal r16_AMOUNT) { R16_AMOUNT = r16_AMOUNT; }
		public String getR17_PRODUCT() { return R17_PRODUCT; }
		public void setR17_PRODUCT(String r17_PRODUCT) { R17_PRODUCT = r17_PRODUCT; }
		public BigDecimal getR17_AMOUNT() { return R17_AMOUNT; }
		public void setR17_AMOUNT(BigDecimal r17_AMOUNT) { R17_AMOUNT = r17_AMOUNT; }
		public String getR18_PRODUCT() { return R18_PRODUCT; }
		public void setR18_PRODUCT(String r18_PRODUCT) { R18_PRODUCT = r18_PRODUCT; }
		public BigDecimal getR18_AMOUNT() { return R18_AMOUNT; }
		public void setR18_AMOUNT(BigDecimal r18_AMOUNT) { R18_AMOUNT = r18_AMOUNT; }
		public String getR19_PRODUCT() { return R19_PRODUCT; }
		public void setR19_PRODUCT(String r19_PRODUCT) { R19_PRODUCT = r19_PRODUCT; }
		public BigDecimal getR19_AMOUNT() { return R19_AMOUNT; }
		public void setR19_AMOUNT(BigDecimal r19_AMOUNT) { R19_AMOUNT = r19_AMOUNT; }
		public String getR20_PRODUCT() { return R20_PRODUCT; }
		public void setR20_PRODUCT(String r20_PRODUCT) { R20_PRODUCT = r20_PRODUCT; }
		public BigDecimal getR20_AMOUNT() { return R20_AMOUNT; }
		public void setR20_AMOUNT(BigDecimal r20_AMOUNT) { R20_AMOUNT = r20_AMOUNT; }
		public String getR24_PRODUCT() { return R24_PRODUCT; }
		public void setR24_PRODUCT(String r24_PRODUCT) { R24_PRODUCT = r24_PRODUCT; }
		public BigDecimal getR24_AMOUNT() { return R24_AMOUNT; }
		public void setR24_AMOUNT(BigDecimal r24_AMOUNT) { R24_AMOUNT = r24_AMOUNT; }
		public String getR25_PRODUCT() { return R25_PRODUCT; }
		public void setR25_PRODUCT(String r25_PRODUCT) { R25_PRODUCT = r25_PRODUCT; }
		public BigDecimal getR25_AMOUNT() { return R25_AMOUNT; }
		public void setR25_AMOUNT(BigDecimal r25_AMOUNT) { R25_AMOUNT = r25_AMOUNT; }
		public String getR26_PRODUCT() { return R26_PRODUCT; }
		public void setR26_PRODUCT(String r26_PRODUCT) { R26_PRODUCT = r26_PRODUCT; }
		public BigDecimal getR26_AMOUNT() { return R26_AMOUNT; }
		public void setR26_AMOUNT(BigDecimal r26_AMOUNT) { R26_AMOUNT = r26_AMOUNT; }
		public String getR27_PRODUCT() { return R27_PRODUCT; }
		public void setR27_PRODUCT(String r27_PRODUCT) { R27_PRODUCT = r27_PRODUCT; }
		public BigDecimal getR27_AMOUNT() { return R27_AMOUNT; }
		public void setR27_AMOUNT(BigDecimal r27_AMOUNT) { R27_AMOUNT = r27_AMOUNT; }
		public String getR28_PRODUCT() { return R28_PRODUCT; }
		public void setR28_PRODUCT(String r28_PRODUCT) { R28_PRODUCT = r28_PRODUCT; }
		public BigDecimal getR28_AMOUNT() { return R28_AMOUNT; }
		public void setR28_AMOUNT(BigDecimal r28_AMOUNT) { R28_AMOUNT = r28_AMOUNT; }
		public String getR29_PRODUCT() { return R29_PRODUCT; }
		public void setR29_PRODUCT(String r29_PRODUCT) { R29_PRODUCT = r29_PRODUCT; }
		public BigDecimal getR29_AMOUNT() { return R29_AMOUNT; }
		public void setR29_AMOUNT(BigDecimal r29_AMOUNT) { R29_AMOUNT = r29_AMOUNT; }
		public String getR36_PRODUCT() { return R36_PRODUCT; }
		public void setR36_PRODUCT(String r36_PRODUCT) { R36_PRODUCT = r36_PRODUCT; }
		public BigDecimal getR36_AMOUNT() { return R36_AMOUNT; }
		public void setR36_AMOUNT(BigDecimal r36_AMOUNT) { R36_AMOUNT = r36_AMOUNT; }
		public String getR37_PRODUCT() { return R37_PRODUCT; }
		public void setR37_PRODUCT(String r37_PRODUCT) { R37_PRODUCT = r37_PRODUCT; }
		public BigDecimal getR37_AMOUNT() { return R37_AMOUNT; }
		public void setR37_AMOUNT(BigDecimal r37_AMOUNT) { R37_AMOUNT = r37_AMOUNT; }
		public String getR38_PRODUCT() { return R38_PRODUCT; }
		public void setR38_PRODUCT(String r38_PRODUCT) { R38_PRODUCT = r38_PRODUCT; }
		public BigDecimal getR38_AMOUNT() { return R38_AMOUNT; }
		public void setR38_AMOUNT(BigDecimal r38_AMOUNT) { R38_AMOUNT = r38_AMOUNT; }
		public String getR39_PRODUCT() { return R39_PRODUCT; }
		public void setR39_PRODUCT(String r39_PRODUCT) { R39_PRODUCT = r39_PRODUCT; }
		public BigDecimal getR39_AMOUNT() { return R39_AMOUNT; }
		public void setR39_AMOUNT(BigDecimal r39_AMOUNT) { R39_AMOUNT = r39_AMOUNT; }
		public String getR40_PRODUCT() { return R40_PRODUCT; }
		public void setR40_PRODUCT(String r40_PRODUCT) { R40_PRODUCT = r40_PRODUCT; }
		public BigDecimal getR40_AMOUNT() { return R40_AMOUNT; }
		public void setR40_AMOUNT(BigDecimal r40_AMOUNT) { R40_AMOUNT = r40_AMOUNT; }
		public String getR41_PRODUCT() { return R41_PRODUCT; }
		public void setR41_PRODUCT(String r41_PRODUCT) { R41_PRODUCT = r41_PRODUCT; }
		public BigDecimal getR41_AMOUNT() { return R41_AMOUNT; }
		public void setR41_AMOUNT(BigDecimal r41_AMOUNT) { R41_AMOUNT = r41_AMOUNT; }
		public String getR44_PRODUCT() { return R44_PRODUCT; }
		public void setR44_PRODUCT(String r44_PRODUCT) { R44_PRODUCT = r44_PRODUCT; }
		public BigDecimal getR44_AMOUNT() { return R44_AMOUNT; }
		public void setR44_AMOUNT(BigDecimal r44_AMOUNT) { R44_AMOUNT = r44_AMOUNT; }
		public String getR45_PRODUCT() { return R45_PRODUCT; }
		public void setR45_PRODUCT(String r45_PRODUCT) { R45_PRODUCT = r45_PRODUCT; }
		public BigDecimal getR45_AMOUNT() { return R45_AMOUNT; }
		public void setR45_AMOUNT(BigDecimal r45_AMOUNT) { R45_AMOUNT = r45_AMOUNT; }
		public String getR46_PRODUCT() { return R46_PRODUCT; }
		public void setR46_PRODUCT(String r46_PRODUCT) { R46_PRODUCT = r46_PRODUCT; }
		public BigDecimal getR46_AMOUNT() { return R46_AMOUNT; }
		public void setR46_AMOUNT(BigDecimal r46_AMOUNT) { R46_AMOUNT = r46_AMOUNT; }
		public String getR50_PRODUCT() { return R50_PRODUCT; }
		public void setR50_PRODUCT(String r50_PRODUCT) { R50_PRODUCT = r50_PRODUCT; }
		public BigDecimal getR50_AMOUNT() { return R50_AMOUNT; }
		public void setR50_AMOUNT(BigDecimal r50_AMOUNT) { R50_AMOUNT = r50_AMOUNT; }
		public String getR51_PRODUCT() { return R51_PRODUCT; }
		public void setR51_PRODUCT(String r51_PRODUCT) { R51_PRODUCT = r51_PRODUCT; }
		public BigDecimal getR51_AMOUNT() { return R51_AMOUNT; }
		public void setR51_AMOUNT(BigDecimal r51_AMOUNT) { R51_AMOUNT = r51_AMOUNT; }
		public String getR52_PRODUCT() { return R52_PRODUCT; }
		public void setR52_PRODUCT(String r52_PRODUCT) { R52_PRODUCT = r52_PRODUCT; }
		public BigDecimal getR52_AMOUNT() { return R52_AMOUNT; }
		public void setR52_AMOUNT(BigDecimal r52_AMOUNT) { R52_AMOUNT = r52_AMOUNT; }
		public String getR53_PRODUCT() { return R53_PRODUCT; }
		public void setR53_PRODUCT(String r53_PRODUCT) { R53_PRODUCT = r53_PRODUCT; }
		public BigDecimal getR53_AMOUNT() { return R53_AMOUNT; }
		public void setR53_AMOUNT(BigDecimal r53_AMOUNT) { R53_AMOUNT = r53_AMOUNT; }
		public String getR54_PRODUCT() { return R54_PRODUCT; }
		public void setR54_PRODUCT(String r54_PRODUCT) { R54_PRODUCT = r54_PRODUCT; }
		public BigDecimal getR54_AMOUNT() { return R54_AMOUNT; }
		public void setR54_AMOUNT(BigDecimal r54_AMOUNT) { R54_AMOUNT = r54_AMOUNT; }
		public String getR55_PRODUCT() { return R55_PRODUCT; }
		public void setR55_PRODUCT(String r55_PRODUCT) { R55_PRODUCT = r55_PRODUCT; }
		public BigDecimal getR55_AMOUNT() { return R55_AMOUNT; }
		public void setR55_AMOUNT(BigDecimal r55_AMOUNT) { R55_AMOUNT = r55_AMOUNT; }
		public String getR58_PRODUCT() { return R58_PRODUCT; }
		public void setR58_PRODUCT(String r58_PRODUCT) { R58_PRODUCT = r58_PRODUCT; }
		public BigDecimal getR58_AMOUNT() { return R58_AMOUNT; }
		public void setR58_AMOUNT(BigDecimal r58_AMOUNT) { R58_AMOUNT = r58_AMOUNT; }
		public String getR59_PRODUCT() { return R59_PRODUCT; }
		public void setR59_PRODUCT(String r59_PRODUCT) { R59_PRODUCT = r59_PRODUCT; }
		public BigDecimal getR59_AMOUNT() { return R59_AMOUNT; }
		public void setR59_AMOUNT(BigDecimal r59_AMOUNT) { R59_AMOUNT = r59_AMOUNT; }
		public String getR60_PRODUCT() { return R60_PRODUCT; }
		public void setR60_PRODUCT(String r60_PRODUCT) { R60_PRODUCT = r60_PRODUCT; }
		public BigDecimal getR60_AMOUNT() { return R60_AMOUNT; }
		public void setR60_AMOUNT(BigDecimal r60_AMOUNT) { R60_AMOUNT = r60_AMOUNT; }
		public Date getReportDate() { return reportDate; }
		public void setReportDate(Date reportDate) { this.reportDate = reportDate; }
		public BigDecimal getReportVersion() { return reportVersion; }
		public void setReportVersion(BigDecimal reportVersion) { this.reportVersion = reportVersion; }
		public Date getReportResubDate() { return reportResubDate; }
		public void setReportResubDate(Date reportResubDate) { this.reportResubDate = reportResubDate; }
		public String getReport_frequency() { return report_frequency; }
		public void setReport_frequency(String report_frequency) { this.report_frequency = report_frequency; }
		public String getReport_code() { return report_code; }
		public void setReport_code(String report_code) { this.report_code = report_code; }
		public String getReport_desc() { return report_desc; }
		public void setReport_desc(String report_desc) { this.report_desc = report_desc; }
		public String getEntity_flg() { return entity_flg; }
		public void setEntity_flg(String entity_flg) { this.entity_flg = entity_flg; }
		public String getModify_flg() { return modify_flg; }
		public void setModify_flg(String modify_flg) { this.modify_flg = modify_flg; }
		public String getDel_flg() { return del_flg; }
		public void setDel_flg(String del_flg) { this.del_flg = del_flg; }
	}

	// =========================================================
	// Inner entity: M_CA3_Resub_Detail_Entity
	// =========================================================
	public static class M_CA3_Resub_Detail_Entity {
		private String R10_PRODUCT;
		private BigDecimal R10_AMOUNT;
		private String R11_PRODUCT;
		private BigDecimal R11_AMOUNT;
		private String R12_PRODUCT;
		private BigDecimal R12_AMOUNT;
		private String R13_PRODUCT;
		private BigDecimal R13_AMOUNT;
		private String R14_PRODUCT;
		private BigDecimal R14_AMOUNT;
		private String R15_PRODUCT;
		private BigDecimal R15_AMOUNT;
		private String R16_PRODUCT;
		private BigDecimal R16_AMOUNT;
		private String R17_PRODUCT;
		private BigDecimal R17_AMOUNT;
		private String R18_PRODUCT;
		private BigDecimal R18_AMOUNT;
		private String R19_PRODUCT;
		private BigDecimal R19_AMOUNT;
		private String R20_PRODUCT;
		private BigDecimal R20_AMOUNT;
		private String R24_PRODUCT;
		private BigDecimal R24_AMOUNT;
		private String R25_PRODUCT;
		private BigDecimal R25_AMOUNT;
		private String R26_PRODUCT;
		private BigDecimal R26_AMOUNT;
		private String R27_PRODUCT;
		private BigDecimal R27_AMOUNT;
		private String R28_PRODUCT;
		private BigDecimal R28_AMOUNT;
		private String R29_PRODUCT;
		private BigDecimal R29_AMOUNT;
		private String R36_PRODUCT;
		private BigDecimal R36_AMOUNT;
		private String R37_PRODUCT;
		private BigDecimal R37_AMOUNT;
		private String R38_PRODUCT;
		private BigDecimal R38_AMOUNT;
		private String R39_PRODUCT;
		private BigDecimal R39_AMOUNT;
		private String R40_PRODUCT;
		private BigDecimal R40_AMOUNT;
		private String R41_PRODUCT;
		private BigDecimal R41_AMOUNT;
		private String R44_PRODUCT;
		private BigDecimal R44_AMOUNT;
		private String R45_PRODUCT;
		private BigDecimal R45_AMOUNT;
		private String R46_PRODUCT;
		private BigDecimal R46_AMOUNT;
		private String R50_PRODUCT;
		private BigDecimal R50_AMOUNT;
		private String R51_PRODUCT;
		private BigDecimal R51_AMOUNT;
		private String R52_PRODUCT;
		private BigDecimal R52_AMOUNT;
		private String R53_PRODUCT;
		private BigDecimal R53_AMOUNT;
		private String R54_PRODUCT;
		private BigDecimal R54_AMOUNT;
		private String R55_PRODUCT;
		private BigDecimal R55_AMOUNT;
		private String R58_PRODUCT;
		private BigDecimal R58_AMOUNT;
		private String R59_PRODUCT;
		private BigDecimal R59_AMOUNT;
		private String R60_PRODUCT;
		private BigDecimal R60_AMOUNT;

		private Date reportDate;
		private BigDecimal reportVersion;
		private Date reportResubDate;
		private String report_frequency;
		private String report_code;
		private String report_desc;
		private String entity_flg;
		private String modify_flg;
		private String del_flg;

		public String getR10_PRODUCT() { return R10_PRODUCT; }
		public void setR10_PRODUCT(String r10_PRODUCT) { R10_PRODUCT = r10_PRODUCT; }
		public BigDecimal getR10_AMOUNT() { return R10_AMOUNT; }
		public void setR10_AMOUNT(BigDecimal r10_AMOUNT) { R10_AMOUNT = r10_AMOUNT; }
		public String getR11_PRODUCT() { return R11_PRODUCT; }
		public void setR11_PRODUCT(String r11_PRODUCT) { R11_PRODUCT = r11_PRODUCT; }
		public BigDecimal getR11_AMOUNT() { return R11_AMOUNT; }
		public void setR11_AMOUNT(BigDecimal r11_AMOUNT) { R11_AMOUNT = r11_AMOUNT; }
		public String getR12_PRODUCT() { return R12_PRODUCT; }
		public void setR12_PRODUCT(String r12_PRODUCT) { R12_PRODUCT = r12_PRODUCT; }
		public BigDecimal getR12_AMOUNT() { return R12_AMOUNT; }
		public void setR12_AMOUNT(BigDecimal r12_AMOUNT) { R12_AMOUNT = r12_AMOUNT; }
		public String getR13_PRODUCT() { return R13_PRODUCT; }
		public void setR13_PRODUCT(String r13_PRODUCT) { R13_PRODUCT = r13_PRODUCT; }
		public BigDecimal getR13_AMOUNT() { return R13_AMOUNT; }
		public void setR13_AMOUNT(BigDecimal r13_AMOUNT) { R13_AMOUNT = r13_AMOUNT; }
		public String getR14_PRODUCT() { return R14_PRODUCT; }
		public void setR14_PRODUCT(String r14_PRODUCT) { R14_PRODUCT = r14_PRODUCT; }
		public BigDecimal getR14_AMOUNT() { return R14_AMOUNT; }
		public void setR14_AMOUNT(BigDecimal r14_AMOUNT) { R14_AMOUNT = r14_AMOUNT; }
		public String getR15_PRODUCT() { return R15_PRODUCT; }
		public void setR15_PRODUCT(String r15_PRODUCT) { R15_PRODUCT = r15_PRODUCT; }
		public BigDecimal getR15_AMOUNT() { return R15_AMOUNT; }
		public void setR15_AMOUNT(BigDecimal r15_AMOUNT) { R15_AMOUNT = r15_AMOUNT; }
		public String getR16_PRODUCT() { return R16_PRODUCT; }
		public void setR16_PRODUCT(String r16_PRODUCT) { R16_PRODUCT = r16_PRODUCT; }
		public BigDecimal getR16_AMOUNT() { return R16_AMOUNT; }
		public void setR16_AMOUNT(BigDecimal r16_AMOUNT) { R16_AMOUNT = r16_AMOUNT; }
		public String getR17_PRODUCT() { return R17_PRODUCT; }
		public void setR17_PRODUCT(String r17_PRODUCT) { R17_PRODUCT = r17_PRODUCT; }
		public BigDecimal getR17_AMOUNT() { return R17_AMOUNT; }
		public void setR17_AMOUNT(BigDecimal r17_AMOUNT) { R17_AMOUNT = r17_AMOUNT; }
		public String getR18_PRODUCT() { return R18_PRODUCT; }
		public void setR18_PRODUCT(String r18_PRODUCT) { R18_PRODUCT = r18_PRODUCT; }
		public BigDecimal getR18_AMOUNT() { return R18_AMOUNT; }
		public void setR18_AMOUNT(BigDecimal r18_AMOUNT) { R18_AMOUNT = r18_AMOUNT; }
		public String getR19_PRODUCT() { return R19_PRODUCT; }
		public void setR19_PRODUCT(String r19_PRODUCT) { R19_PRODUCT = r19_PRODUCT; }
		public BigDecimal getR19_AMOUNT() { return R19_AMOUNT; }
		public void setR19_AMOUNT(BigDecimal r19_AMOUNT) { R19_AMOUNT = r19_AMOUNT; }
		public String getR20_PRODUCT() { return R20_PRODUCT; }
		public void setR20_PRODUCT(String r20_PRODUCT) { R20_PRODUCT = r20_PRODUCT; }
		public BigDecimal getR20_AMOUNT() { return R20_AMOUNT; }
		public void setR20_AMOUNT(BigDecimal r20_AMOUNT) { R20_AMOUNT = r20_AMOUNT; }
		public String getR24_PRODUCT() { return R24_PRODUCT; }
		public void setR24_PRODUCT(String r24_PRODUCT) { R24_PRODUCT = r24_PRODUCT; }
		public BigDecimal getR24_AMOUNT() { return R24_AMOUNT; }
		public void setR24_AMOUNT(BigDecimal r24_AMOUNT) { R24_AMOUNT = r24_AMOUNT; }
		public String getR25_PRODUCT() { return R25_PRODUCT; }
		public void setR25_PRODUCT(String r25_PRODUCT) { R25_PRODUCT = r25_PRODUCT; }
		public BigDecimal getR25_AMOUNT() { return R25_AMOUNT; }
		public void setR25_AMOUNT(BigDecimal r25_AMOUNT) { R25_AMOUNT = r25_AMOUNT; }
		public String getR26_PRODUCT() { return R26_PRODUCT; }
		public void setR26_PRODUCT(String r26_PRODUCT) { R26_PRODUCT = r26_PRODUCT; }
		public BigDecimal getR26_AMOUNT() { return R26_AMOUNT; }
		public void setR26_AMOUNT(BigDecimal r26_AMOUNT) { R26_AMOUNT = r26_AMOUNT; }
		public String getR27_PRODUCT() { return R27_PRODUCT; }
		public void setR27_PRODUCT(String r27_PRODUCT) { R27_PRODUCT = r27_PRODUCT; }
		public BigDecimal getR27_AMOUNT() { return R27_AMOUNT; }
		public void setR27_AMOUNT(BigDecimal r27_AMOUNT) { R27_AMOUNT = r27_AMOUNT; }
		public String getR28_PRODUCT() { return R28_PRODUCT; }
		public void setR28_PRODUCT(String r28_PRODUCT) { R28_PRODUCT = r28_PRODUCT; }
		public BigDecimal getR28_AMOUNT() { return R28_AMOUNT; }
		public void setR28_AMOUNT(BigDecimal r28_AMOUNT) { R28_AMOUNT = r28_AMOUNT; }
		public String getR29_PRODUCT() { return R29_PRODUCT; }
		public void setR29_PRODUCT(String r29_PRODUCT) { R29_PRODUCT = r29_PRODUCT; }
		public BigDecimal getR29_AMOUNT() { return R29_AMOUNT; }
		public void setR29_AMOUNT(BigDecimal r29_AMOUNT) { R29_AMOUNT = r29_AMOUNT; }
		public String getR36_PRODUCT() { return R36_PRODUCT; }
		public void setR36_PRODUCT(String r36_PRODUCT) { R36_PRODUCT = r36_PRODUCT; }
		public BigDecimal getR36_AMOUNT() { return R36_AMOUNT; }
		public void setR36_AMOUNT(BigDecimal r36_AMOUNT) { R36_AMOUNT = r36_AMOUNT; }
		public String getR37_PRODUCT() { return R37_PRODUCT; }
		public void setR37_PRODUCT(String r37_PRODUCT) { R37_PRODUCT = r37_PRODUCT; }
		public BigDecimal getR37_AMOUNT() { return R37_AMOUNT; }
		public void setR37_AMOUNT(BigDecimal r37_AMOUNT) { R37_AMOUNT = r37_AMOUNT; }
		public String getR38_PRODUCT() { return R38_PRODUCT; }
		public void setR38_PRODUCT(String r38_PRODUCT) { R38_PRODUCT = r38_PRODUCT; }
		public BigDecimal getR38_AMOUNT() { return R38_AMOUNT; }
		public void setR38_AMOUNT(BigDecimal r38_AMOUNT) { R38_AMOUNT = r38_AMOUNT; }
		public String getR39_PRODUCT() { return R39_PRODUCT; }
		public void setR39_PRODUCT(String r39_PRODUCT) { R39_PRODUCT = r39_PRODUCT; }
		public BigDecimal getR39_AMOUNT() { return R39_AMOUNT; }
		public void setR39_AMOUNT(BigDecimal r39_AMOUNT) { R39_AMOUNT = r39_AMOUNT; }
		public String getR40_PRODUCT() { return R40_PRODUCT; }
		public void setR40_PRODUCT(String r40_PRODUCT) { R40_PRODUCT = r40_PRODUCT; }
		public BigDecimal getR40_AMOUNT() { return R40_AMOUNT; }
		public void setR40_AMOUNT(BigDecimal r40_AMOUNT) { R40_AMOUNT = r40_AMOUNT; }
		public String getR41_PRODUCT() { return R41_PRODUCT; }
		public void setR41_PRODUCT(String r41_PRODUCT) { R41_PRODUCT = r41_PRODUCT; }
		public BigDecimal getR41_AMOUNT() { return R41_AMOUNT; }
		public void setR41_AMOUNT(BigDecimal r41_AMOUNT) { R41_AMOUNT = r41_AMOUNT; }
		public String getR44_PRODUCT() { return R44_PRODUCT; }
		public void setR44_PRODUCT(String r44_PRODUCT) { R44_PRODUCT = r44_PRODUCT; }
		public BigDecimal getR44_AMOUNT() { return R44_AMOUNT; }
		public void setR44_AMOUNT(BigDecimal r44_AMOUNT) { R44_AMOUNT = r44_AMOUNT; }
		public String getR45_PRODUCT() { return R45_PRODUCT; }
		public void setR45_PRODUCT(String r45_PRODUCT) { R45_PRODUCT = r45_PRODUCT; }
		public BigDecimal getR45_AMOUNT() { return R45_AMOUNT; }
		public void setR45_AMOUNT(BigDecimal r45_AMOUNT) { R45_AMOUNT = r45_AMOUNT; }
		public String getR46_PRODUCT() { return R46_PRODUCT; }
		public void setR46_PRODUCT(String r46_PRODUCT) { R46_PRODUCT = r46_PRODUCT; }
		public BigDecimal getR46_AMOUNT() { return R46_AMOUNT; }
		public void setR46_AMOUNT(BigDecimal r46_AMOUNT) { R46_AMOUNT = r46_AMOUNT; }
		public String getR50_PRODUCT() { return R50_PRODUCT; }
		public void setR50_PRODUCT(String r50_PRODUCT) { R50_PRODUCT = r50_PRODUCT; }
		public BigDecimal getR50_AMOUNT() { return R50_AMOUNT; }
		public void setR50_AMOUNT(BigDecimal r50_AMOUNT) { R50_AMOUNT = r50_AMOUNT; }
		public String getR51_PRODUCT() { return R51_PRODUCT; }
		public void setR51_PRODUCT(String r51_PRODUCT) { R51_PRODUCT = r51_PRODUCT; }
		public BigDecimal getR51_AMOUNT() { return R51_AMOUNT; }
		public void setR51_AMOUNT(BigDecimal r51_AMOUNT) { R51_AMOUNT = r51_AMOUNT; }
		public String getR52_PRODUCT() { return R52_PRODUCT; }
		public void setR52_PRODUCT(String r52_PRODUCT) { R52_PRODUCT = r52_PRODUCT; }
		public BigDecimal getR52_AMOUNT() { return R52_AMOUNT; }
		public void setR52_AMOUNT(BigDecimal r52_AMOUNT) { R52_AMOUNT = r52_AMOUNT; }
		public String getR53_PRODUCT() { return R53_PRODUCT; }
		public void setR53_PRODUCT(String r53_PRODUCT) { R53_PRODUCT = r53_PRODUCT; }
		public BigDecimal getR53_AMOUNT() { return R53_AMOUNT; }
		public void setR53_AMOUNT(BigDecimal r53_AMOUNT) { R53_AMOUNT = r53_AMOUNT; }
		public String getR54_PRODUCT() { return R54_PRODUCT; }
		public void setR54_PRODUCT(String r54_PRODUCT) { R54_PRODUCT = r54_PRODUCT; }
		public BigDecimal getR54_AMOUNT() { return R54_AMOUNT; }
		public void setR54_AMOUNT(BigDecimal r54_AMOUNT) { R54_AMOUNT = r54_AMOUNT; }
		public String getR55_PRODUCT() { return R55_PRODUCT; }
		public void setR55_PRODUCT(String r55_PRODUCT) { R55_PRODUCT = r55_PRODUCT; }
		public BigDecimal getR55_AMOUNT() { return R55_AMOUNT; }
		public void setR55_AMOUNT(BigDecimal r55_AMOUNT) { R55_AMOUNT = r55_AMOUNT; }
		public String getR58_PRODUCT() { return R58_PRODUCT; }
		public void setR58_PRODUCT(String r58_PRODUCT) { R58_PRODUCT = r58_PRODUCT; }
		public BigDecimal getR58_AMOUNT() { return R58_AMOUNT; }
		public void setR58_AMOUNT(BigDecimal r58_AMOUNT) { R58_AMOUNT = r58_AMOUNT; }
		public String getR59_PRODUCT() { return R59_PRODUCT; }
		public void setR59_PRODUCT(String r59_PRODUCT) { R59_PRODUCT = r59_PRODUCT; }
		public BigDecimal getR59_AMOUNT() { return R59_AMOUNT; }
		public void setR59_AMOUNT(BigDecimal r59_AMOUNT) { R59_AMOUNT = r59_AMOUNT; }
		public String getR60_PRODUCT() { return R60_PRODUCT; }
		public void setR60_PRODUCT(String r60_PRODUCT) { R60_PRODUCT = r60_PRODUCT; }
		public BigDecimal getR60_AMOUNT() { return R60_AMOUNT; }
		public void setR60_AMOUNT(BigDecimal r60_AMOUNT) { R60_AMOUNT = r60_AMOUNT; }
		public Date getReportDate() { return reportDate; }
		public void setReportDate(Date reportDate) { this.reportDate = reportDate; }
		public BigDecimal getReportVersion() { return reportVersion; }
		public void setReportVersion(BigDecimal reportVersion) { this.reportVersion = reportVersion; }
		public Date getReportResubDate() { return reportResubDate; }
		public void setReportResubDate(Date reportResubDate) { this.reportResubDate = reportResubDate; }
		public String getReport_frequency() { return report_frequency; }
		public void setReport_frequency(String report_frequency) { this.report_frequency = report_frequency; }
		public String getReport_code() { return report_code; }
		public void setReport_code(String report_code) { this.report_code = report_code; }
		public String getReport_desc() { return report_desc; }
		public void setReport_desc(String report_desc) { this.report_desc = report_desc; }
		public String getEntity_flg() { return entity_flg; }
		public void setEntity_flg(String entity_flg) { this.entity_flg = entity_flg; }
		public String getModify_flg() { return modify_flg; }
		public void setModify_flg(String modify_flg) { this.modify_flg = modify_flg; }
		public String getDel_flg() { return del_flg; }
		public void setDel_flg(String del_flg) { this.del_flg = del_flg; }
	}

	class M_CA3SummaryRowMapper implements RowMapper<M_CA3_Summary_Entity> {
		@Override
		public M_CA3_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_CA3_Summary_Entity obj = new M_CA3_Summary_Entity();
			obj.setREPORT_DATE(rs.getDate("REPORT_DATE"));
			obj.setREPORT_VERSION(rs.getBigDecimal("REPORT_VERSION"));
			obj.setREPORT_FREQUENCY(rs.getString("REPORT_FREQUENCY"));
			obj.setREPORT_CODE(rs.getString("REPORT_CODE"));
			obj.setREPORT_DESC(rs.getString("REPORT_DESC"));
			obj.setENTITY_FLG(rs.getString("ENTITY_FLG"));
			obj.setMODIFY_FLG(rs.getString("MODIFY_FLG"));
			obj.setDEL_FLG(rs.getString("DEL_FLG"));
			obj.setR10_PRODUCT(rs.getString("R10_PRODUCT")); obj.setR10_AMOUNT(rs.getBigDecimal("R10_AMOUNT"));
			obj.setR11_PRODUCT(rs.getString("R11_PRODUCT")); obj.setR11_AMOUNT(rs.getBigDecimal("R11_AMOUNT"));
			obj.setR12_PRODUCT(rs.getString("R12_PRODUCT")); obj.setR12_AMOUNT(rs.getBigDecimal("R12_AMOUNT"));
			obj.setR13_PRODUCT(rs.getString("R13_PRODUCT")); obj.setR13_AMOUNT(rs.getBigDecimal("R13_AMOUNT"));
			obj.setR14_PRODUCT(rs.getString("R14_PRODUCT")); obj.setR14_AMOUNT(rs.getBigDecimal("R14_AMOUNT"));
			obj.setR15_PRODUCT(rs.getString("R15_PRODUCT")); obj.setR15_AMOUNT(rs.getBigDecimal("R15_AMOUNT"));
			obj.setR16_PRODUCT(rs.getString("R16_PRODUCT")); obj.setR16_AMOUNT(rs.getBigDecimal("R16_AMOUNT"));
			obj.setR17_PRODUCT(rs.getString("R17_PRODUCT")); obj.setR17_AMOUNT(rs.getBigDecimal("R17_AMOUNT"));
			obj.setR18_PRODUCT(rs.getString("R18_PRODUCT")); obj.setR18_AMOUNT(rs.getBigDecimal("R18_AMOUNT"));
			obj.setR19_PRODUCT(rs.getString("R19_PRODUCT")); obj.setR19_AMOUNT(rs.getBigDecimal("R19_AMOUNT"));
			obj.setR20_PRODUCT(rs.getString("R20_PRODUCT")); obj.setR20_AMOUNT(rs.getBigDecimal("R20_AMOUNT"));
			obj.setR24_PRODUCT(rs.getString("R24_PRODUCT")); obj.setR24_AMOUNT(rs.getBigDecimal("R24_AMOUNT"));
			obj.setR25_PRODUCT(rs.getString("R25_PRODUCT")); obj.setR25_AMOUNT(rs.getBigDecimal("R25_AMOUNT"));
			obj.setR26_PRODUCT(rs.getString("R26_PRODUCT")); obj.setR26_AMOUNT(rs.getBigDecimal("R26_AMOUNT"));
			obj.setR27_PRODUCT(rs.getString("R27_PRODUCT")); obj.setR27_AMOUNT(rs.getBigDecimal("R27_AMOUNT"));
			obj.setR28_PRODUCT(rs.getString("R28_PRODUCT")); obj.setR28_AMOUNT(rs.getBigDecimal("R28_AMOUNT"));
			obj.setR29_PRODUCT(rs.getString("R29_PRODUCT")); obj.setR29_AMOUNT(rs.getBigDecimal("R29_AMOUNT"));
			obj.setR36_PRODUCT(rs.getString("R36_PRODUCT")); obj.setR36_AMOUNT(rs.getBigDecimal("R36_AMOUNT"));
			obj.setR37_PRODUCT(rs.getString("R37_PRODUCT")); obj.setR37_AMOUNT(rs.getBigDecimal("R37_AMOUNT"));
			obj.setR38_PRODUCT(rs.getString("R38_PRODUCT")); obj.setR38_AMOUNT(rs.getBigDecimal("R38_AMOUNT"));
			obj.setR39_PRODUCT(rs.getString("R39_PRODUCT")); obj.setR39_AMOUNT(rs.getBigDecimal("R39_AMOUNT"));
			obj.setR40_PRODUCT(rs.getString("R40_PRODUCT")); obj.setR40_AMOUNT(rs.getBigDecimal("R40_AMOUNT"));
			obj.setR41_PRODUCT(rs.getString("R41_PRODUCT")); obj.setR41_AMOUNT(rs.getBigDecimal("R41_AMOUNT"));
			obj.setR44_PRODUCT(rs.getString("R44_PRODUCT")); obj.setR44_AMOUNT(rs.getBigDecimal("R44_AMOUNT"));
			obj.setR45_PRODUCT(rs.getString("R45_PRODUCT")); obj.setR45_AMOUNT(rs.getBigDecimal("R45_AMOUNT"));
			obj.setR46_PRODUCT(rs.getString("R46_PRODUCT")); obj.setR46_AMOUNT(rs.getBigDecimal("R46_AMOUNT"));
			obj.setR50_PRODUCT(rs.getString("R50_PRODUCT")); obj.setR50_AMOUNT(rs.getBigDecimal("R50_AMOUNT"));
			obj.setR51_PRODUCT(rs.getString("R51_PRODUCT")); obj.setR51_AMOUNT(rs.getBigDecimal("R51_AMOUNT"));
			obj.setR52_PRODUCT(rs.getString("R52_PRODUCT")); obj.setR52_AMOUNT(rs.getBigDecimal("R52_AMOUNT"));
			obj.setR53_PRODUCT(rs.getString("R53_PRODUCT")); obj.setR53_AMOUNT(rs.getBigDecimal("R53_AMOUNT"));
			obj.setR54_PRODUCT(rs.getString("R54_PRODUCT")); obj.setR54_AMOUNT(rs.getBigDecimal("R54_AMOUNT"));
			obj.setR55_PRODUCT(rs.getString("R55_PRODUCT")); obj.setR55_AMOUNT(rs.getBigDecimal("R55_AMOUNT"));
			obj.setR58_PRODUCT(rs.getString("R58_PRODUCT")); obj.setR58_AMOUNT(rs.getBigDecimal("R58_AMOUNT"));
			obj.setR59_PRODUCT(rs.getString("R59_PRODUCT")); obj.setR59_AMOUNT(rs.getBigDecimal("R59_AMOUNT"));
			obj.setR60_PRODUCT(rs.getString("R60_PRODUCT")); obj.setR60_AMOUNT(rs.getBigDecimal("R60_AMOUNT"));
			return obj;
		}
	}

	class M_CA3DetailRowMapper implements RowMapper<M_CA3_Detail_Entity> {
		@Override
		public M_CA3_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_CA3_Detail_Entity obj = new M_CA3_Detail_Entity();
			obj.setREPORT_DATE(rs.getDate("REPORT_DATE"));
			obj.setREPORT_VERSION(rs.getBigDecimal("REPORT_VERSION"));
			obj.setREPORT_FREQUENCY(rs.getString("REPORT_FREQUENCY"));
			obj.setREPORT_CODE(rs.getString("REPORT_CODE"));
			obj.setREPORT_DESC(rs.getString("REPORT_DESC"));
			obj.setENTITY_FLG(rs.getString("ENTITY_FLG"));
			obj.setMODIFY_FLG(rs.getString("MODIFY_FLG"));
			obj.setDEL_FLG(rs.getString("DEL_FLG"));
			obj.setR10_PRODUCT(rs.getString("R10_PRODUCT")); obj.setR10_AMOUNT(rs.getBigDecimal("R10_AMOUNT"));
			obj.setR11_PRODUCT(rs.getString("R11_PRODUCT")); obj.setR11_AMOUNT(rs.getBigDecimal("R11_AMOUNT"));
			obj.setR12_PRODUCT(rs.getString("R12_PRODUCT")); obj.setR12_AMOUNT(rs.getBigDecimal("R12_AMOUNT"));
			obj.setR13_PRODUCT(rs.getString("R13_PRODUCT")); obj.setR13_AMOUNT(rs.getBigDecimal("R13_AMOUNT"));
			obj.setR14_PRODUCT(rs.getString("R14_PRODUCT")); obj.setR14_AMOUNT(rs.getBigDecimal("R14_AMOUNT"));
			obj.setR15_PRODUCT(rs.getString("R15_PRODUCT")); obj.setR15_AMOUNT(rs.getBigDecimal("R15_AMOUNT"));
			obj.setR16_PRODUCT(rs.getString("R16_PRODUCT")); obj.setR16_AMOUNT(rs.getBigDecimal("R16_AMOUNT"));
			obj.setR17_PRODUCT(rs.getString("R17_PRODUCT")); obj.setR17_AMOUNT(rs.getBigDecimal("R17_AMOUNT"));
			obj.setR18_PRODUCT(rs.getString("R18_PRODUCT")); obj.setR18_AMOUNT(rs.getBigDecimal("R18_AMOUNT"));
			obj.setR19_PRODUCT(rs.getString("R19_PRODUCT")); obj.setR19_AMOUNT(rs.getBigDecimal("R19_AMOUNT"));
			obj.setR20_PRODUCT(rs.getString("R20_PRODUCT")); obj.setR20_AMOUNT(rs.getBigDecimal("R20_AMOUNT"));
			obj.setR24_PRODUCT(rs.getString("R24_PRODUCT")); obj.setR24_AMOUNT(rs.getBigDecimal("R24_AMOUNT"));
			obj.setR25_PRODUCT(rs.getString("R25_PRODUCT")); obj.setR25_AMOUNT(rs.getBigDecimal("R25_AMOUNT"));
			obj.setR26_PRODUCT(rs.getString("R26_PRODUCT")); obj.setR26_AMOUNT(rs.getBigDecimal("R26_AMOUNT"));
			obj.setR27_PRODUCT(rs.getString("R27_PRODUCT")); obj.setR27_AMOUNT(rs.getBigDecimal("R27_AMOUNT"));
			obj.setR28_PRODUCT(rs.getString("R28_PRODUCT")); obj.setR28_AMOUNT(rs.getBigDecimal("R28_AMOUNT"));
			obj.setR29_PRODUCT(rs.getString("R29_PRODUCT")); obj.setR29_AMOUNT(rs.getBigDecimal("R29_AMOUNT"));
			obj.setR36_PRODUCT(rs.getString("R36_PRODUCT")); obj.setR36_AMOUNT(rs.getBigDecimal("R36_AMOUNT"));
			obj.setR37_PRODUCT(rs.getString("R37_PRODUCT")); obj.setR37_AMOUNT(rs.getBigDecimal("R37_AMOUNT"));
			obj.setR38_PRODUCT(rs.getString("R38_PRODUCT")); obj.setR38_AMOUNT(rs.getBigDecimal("R38_AMOUNT"));
			obj.setR39_PRODUCT(rs.getString("R39_PRODUCT")); obj.setR39_AMOUNT(rs.getBigDecimal("R39_AMOUNT"));
			obj.setR40_PRODUCT(rs.getString("R40_PRODUCT")); obj.setR40_AMOUNT(rs.getBigDecimal("R40_AMOUNT"));
			obj.setR41_PRODUCT(rs.getString("R41_PRODUCT")); obj.setR41_AMOUNT(rs.getBigDecimal("R41_AMOUNT"));
			obj.setR44_PRODUCT(rs.getString("R44_PRODUCT")); obj.setR44_AMOUNT(rs.getBigDecimal("R44_AMOUNT"));
			obj.setR45_PRODUCT(rs.getString("R45_PRODUCT")); obj.setR45_AMOUNT(rs.getBigDecimal("R45_AMOUNT"));
			obj.setR46_PRODUCT(rs.getString("R46_PRODUCT")); obj.setR46_AMOUNT(rs.getBigDecimal("R46_AMOUNT"));
			obj.setR50_PRODUCT(rs.getString("R50_PRODUCT")); obj.setR50_AMOUNT(rs.getBigDecimal("R50_AMOUNT"));
			obj.setR51_PRODUCT(rs.getString("R51_PRODUCT")); obj.setR51_AMOUNT(rs.getBigDecimal("R51_AMOUNT"));
			obj.setR52_PRODUCT(rs.getString("R52_PRODUCT")); obj.setR52_AMOUNT(rs.getBigDecimal("R52_AMOUNT"));
			obj.setR53_PRODUCT(rs.getString("R53_PRODUCT")); obj.setR53_AMOUNT(rs.getBigDecimal("R53_AMOUNT"));
			obj.setR54_PRODUCT(rs.getString("R54_PRODUCT")); obj.setR54_AMOUNT(rs.getBigDecimal("R54_AMOUNT"));
			obj.setR55_PRODUCT(rs.getString("R55_PRODUCT")); obj.setR55_AMOUNT(rs.getBigDecimal("R55_AMOUNT"));
			obj.setR58_PRODUCT(rs.getString("R58_PRODUCT")); obj.setR58_AMOUNT(rs.getBigDecimal("R58_AMOUNT"));
			obj.setR59_PRODUCT(rs.getString("R59_PRODUCT")); obj.setR59_AMOUNT(rs.getBigDecimal("R59_AMOUNT"));
			obj.setR60_PRODUCT(rs.getString("R60_PRODUCT")); obj.setR60_AMOUNT(rs.getBigDecimal("R60_AMOUNT"));
			return obj;
		}
	}

	class M_CA3ArchivalSummaryRowMapper implements RowMapper<M_CA3_Archival_Summary_Entity> {
		@Override
		public M_CA3_Archival_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_CA3_Archival_Summary_Entity obj = new M_CA3_Archival_Summary_Entity();
			obj.setReportDate(rs.getDate("REPORT_DATE"));
			obj.setReportVersion(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR10_PRODUCT(rs.getString("R10_PRODUCT")); obj.setR10_AMOUNT(rs.getBigDecimal("R10_AMOUNT"));
			obj.setR11_PRODUCT(rs.getString("R11_PRODUCT")); obj.setR11_AMOUNT(rs.getBigDecimal("R11_AMOUNT"));
			obj.setR12_PRODUCT(rs.getString("R12_PRODUCT")); obj.setR12_AMOUNT(rs.getBigDecimal("R12_AMOUNT"));
			obj.setR13_PRODUCT(rs.getString("R13_PRODUCT")); obj.setR13_AMOUNT(rs.getBigDecimal("R13_AMOUNT"));
			obj.setR14_PRODUCT(rs.getString("R14_PRODUCT")); obj.setR14_AMOUNT(rs.getBigDecimal("R14_AMOUNT"));
			obj.setR15_PRODUCT(rs.getString("R15_PRODUCT")); obj.setR15_AMOUNT(rs.getBigDecimal("R15_AMOUNT"));
			obj.setR16_PRODUCT(rs.getString("R16_PRODUCT")); obj.setR16_AMOUNT(rs.getBigDecimal("R16_AMOUNT"));
			obj.setR17_PRODUCT(rs.getString("R17_PRODUCT")); obj.setR17_AMOUNT(rs.getBigDecimal("R17_AMOUNT"));
			obj.setR18_PRODUCT(rs.getString("R18_PRODUCT")); obj.setR18_AMOUNT(rs.getBigDecimal("R18_AMOUNT"));
			obj.setR19_PRODUCT(rs.getString("R19_PRODUCT")); obj.setR19_AMOUNT(rs.getBigDecimal("R19_AMOUNT"));
			obj.setR20_PRODUCT(rs.getString("R20_PRODUCT")); obj.setR20_AMOUNT(rs.getBigDecimal("R20_AMOUNT"));
			obj.setR24_PRODUCT(rs.getString("R24_PRODUCT")); obj.setR24_AMOUNT(rs.getBigDecimal("R24_AMOUNT"));
			obj.setR25_PRODUCT(rs.getString("R25_PRODUCT")); obj.setR25_AMOUNT(rs.getBigDecimal("R25_AMOUNT"));
			obj.setR26_PRODUCT(rs.getString("R26_PRODUCT")); obj.setR26_AMOUNT(rs.getBigDecimal("R26_AMOUNT"));
			obj.setR27_PRODUCT(rs.getString("R27_PRODUCT")); obj.setR27_AMOUNT(rs.getBigDecimal("R27_AMOUNT"));
			obj.setR28_PRODUCT(rs.getString("R28_PRODUCT")); obj.setR28_AMOUNT(rs.getBigDecimal("R28_AMOUNT"));
			obj.setR29_PRODUCT(rs.getString("R29_PRODUCT")); obj.setR29_AMOUNT(rs.getBigDecimal("R29_AMOUNT"));
			obj.setR36_PRODUCT(rs.getString("R36_PRODUCT")); obj.setR36_AMOUNT(rs.getBigDecimal("R36_AMOUNT"));
			obj.setR37_PRODUCT(rs.getString("R37_PRODUCT")); obj.setR37_AMOUNT(rs.getBigDecimal("R37_AMOUNT"));
			obj.setR38_PRODUCT(rs.getString("R38_PRODUCT")); obj.setR38_AMOUNT(rs.getBigDecimal("R38_AMOUNT"));
			obj.setR39_PRODUCT(rs.getString("R39_PRODUCT")); obj.setR39_AMOUNT(rs.getBigDecimal("R39_AMOUNT"));
			obj.setR40_PRODUCT(rs.getString("R40_PRODUCT")); obj.setR40_AMOUNT(rs.getBigDecimal("R40_AMOUNT"));
			obj.setR41_PRODUCT(rs.getString("R41_PRODUCT")); obj.setR41_AMOUNT(rs.getBigDecimal("R41_AMOUNT"));
			obj.setR44_PRODUCT(rs.getString("R44_PRODUCT")); obj.setR44_AMOUNT(rs.getBigDecimal("R44_AMOUNT"));
			obj.setR45_PRODUCT(rs.getString("R45_PRODUCT")); obj.setR45_AMOUNT(rs.getBigDecimal("R45_AMOUNT"));
			obj.setR46_PRODUCT(rs.getString("R46_PRODUCT")); obj.setR46_AMOUNT(rs.getBigDecimal("R46_AMOUNT"));
			obj.setR50_PRODUCT(rs.getString("R50_PRODUCT")); obj.setR50_AMOUNT(rs.getBigDecimal("R50_AMOUNT"));
			obj.setR51_PRODUCT(rs.getString("R51_PRODUCT")); obj.setR51_AMOUNT(rs.getBigDecimal("R51_AMOUNT"));
			obj.setR52_PRODUCT(rs.getString("R52_PRODUCT")); obj.setR52_AMOUNT(rs.getBigDecimal("R52_AMOUNT"));
			obj.setR53_PRODUCT(rs.getString("R53_PRODUCT")); obj.setR53_AMOUNT(rs.getBigDecimal("R53_AMOUNT"));
			obj.setR54_PRODUCT(rs.getString("R54_PRODUCT")); obj.setR54_AMOUNT(rs.getBigDecimal("R54_AMOUNT"));
			obj.setR55_PRODUCT(rs.getString("R55_PRODUCT")); obj.setR55_AMOUNT(rs.getBigDecimal("R55_AMOUNT"));
			obj.setR58_PRODUCT(rs.getString("R58_PRODUCT")); obj.setR58_AMOUNT(rs.getBigDecimal("R58_AMOUNT"));
			obj.setR59_PRODUCT(rs.getString("R59_PRODUCT")); obj.setR59_AMOUNT(rs.getBigDecimal("R59_AMOUNT"));
			obj.setR60_PRODUCT(rs.getString("R60_PRODUCT")); obj.setR60_AMOUNT(rs.getBigDecimal("R60_AMOUNT"));
			return obj;
		}
	}

	class M_CA3ArchivalDetailRowMapper implements RowMapper<M_CA3_Archival_Detail_Entity> {
		@Override
		public M_CA3_Archival_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_CA3_Archival_Detail_Entity obj = new M_CA3_Archival_Detail_Entity();
			obj.setReportDate(rs.getDate("REPORT_DATE"));
			obj.setReportVersion(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR10_PRODUCT(rs.getString("R10_PRODUCT")); obj.setR10_AMOUNT(rs.getBigDecimal("R10_AMOUNT"));
			obj.setR11_PRODUCT(rs.getString("R11_PRODUCT")); obj.setR11_AMOUNT(rs.getBigDecimal("R11_AMOUNT"));
			obj.setR12_PRODUCT(rs.getString("R12_PRODUCT")); obj.setR12_AMOUNT(rs.getBigDecimal("R12_AMOUNT"));
			obj.setR13_PRODUCT(rs.getString("R13_PRODUCT")); obj.setR13_AMOUNT(rs.getBigDecimal("R13_AMOUNT"));
			obj.setR14_PRODUCT(rs.getString("R14_PRODUCT")); obj.setR14_AMOUNT(rs.getBigDecimal("R14_AMOUNT"));
			obj.setR15_PRODUCT(rs.getString("R15_PRODUCT")); obj.setR15_AMOUNT(rs.getBigDecimal("R15_AMOUNT"));
			obj.setR16_PRODUCT(rs.getString("R16_PRODUCT")); obj.setR16_AMOUNT(rs.getBigDecimal("R16_AMOUNT"));
			obj.setR17_PRODUCT(rs.getString("R17_PRODUCT")); obj.setR17_AMOUNT(rs.getBigDecimal("R17_AMOUNT"));
			obj.setR18_PRODUCT(rs.getString("R18_PRODUCT")); obj.setR18_AMOUNT(rs.getBigDecimal("R18_AMOUNT"));
			obj.setR19_PRODUCT(rs.getString("R19_PRODUCT")); obj.setR19_AMOUNT(rs.getBigDecimal("R19_AMOUNT"));
			obj.setR20_PRODUCT(rs.getString("R20_PRODUCT")); obj.setR20_AMOUNT(rs.getBigDecimal("R20_AMOUNT"));
			obj.setR24_PRODUCT(rs.getString("R24_PRODUCT")); obj.setR24_AMOUNT(rs.getBigDecimal("R24_AMOUNT"));
			obj.setR25_PRODUCT(rs.getString("R25_PRODUCT")); obj.setR25_AMOUNT(rs.getBigDecimal("R25_AMOUNT"));
			obj.setR26_PRODUCT(rs.getString("R26_PRODUCT")); obj.setR26_AMOUNT(rs.getBigDecimal("R26_AMOUNT"));
			obj.setR27_PRODUCT(rs.getString("R27_PRODUCT")); obj.setR27_AMOUNT(rs.getBigDecimal("R27_AMOUNT"));
			obj.setR28_PRODUCT(rs.getString("R28_PRODUCT")); obj.setR28_AMOUNT(rs.getBigDecimal("R28_AMOUNT"));
			obj.setR29_PRODUCT(rs.getString("R29_PRODUCT")); obj.setR29_AMOUNT(rs.getBigDecimal("R29_AMOUNT"));
			obj.setR36_PRODUCT(rs.getString("R36_PRODUCT")); obj.setR36_AMOUNT(rs.getBigDecimal("R36_AMOUNT"));
			obj.setR37_PRODUCT(rs.getString("R37_PRODUCT")); obj.setR37_AMOUNT(rs.getBigDecimal("R37_AMOUNT"));
			obj.setR38_PRODUCT(rs.getString("R38_PRODUCT")); obj.setR38_AMOUNT(rs.getBigDecimal("R38_AMOUNT"));
			obj.setR39_PRODUCT(rs.getString("R39_PRODUCT")); obj.setR39_AMOUNT(rs.getBigDecimal("R39_AMOUNT"));
			obj.setR40_PRODUCT(rs.getString("R40_PRODUCT")); obj.setR40_AMOUNT(rs.getBigDecimal("R40_AMOUNT"));
			obj.setR41_PRODUCT(rs.getString("R41_PRODUCT")); obj.setR41_AMOUNT(rs.getBigDecimal("R41_AMOUNT"));
			obj.setR44_PRODUCT(rs.getString("R44_PRODUCT")); obj.setR44_AMOUNT(rs.getBigDecimal("R44_AMOUNT"));
			obj.setR45_PRODUCT(rs.getString("R45_PRODUCT")); obj.setR45_AMOUNT(rs.getBigDecimal("R45_AMOUNT"));
			obj.setR46_PRODUCT(rs.getString("R46_PRODUCT")); obj.setR46_AMOUNT(rs.getBigDecimal("R46_AMOUNT"));
			obj.setR50_PRODUCT(rs.getString("R50_PRODUCT")); obj.setR50_AMOUNT(rs.getBigDecimal("R50_AMOUNT"));
			obj.setR51_PRODUCT(rs.getString("R51_PRODUCT")); obj.setR51_AMOUNT(rs.getBigDecimal("R51_AMOUNT"));
			obj.setR52_PRODUCT(rs.getString("R52_PRODUCT")); obj.setR52_AMOUNT(rs.getBigDecimal("R52_AMOUNT"));
			obj.setR53_PRODUCT(rs.getString("R53_PRODUCT")); obj.setR53_AMOUNT(rs.getBigDecimal("R53_AMOUNT"));
			obj.setR54_PRODUCT(rs.getString("R54_PRODUCT")); obj.setR54_AMOUNT(rs.getBigDecimal("R54_AMOUNT"));
			obj.setR55_PRODUCT(rs.getString("R55_PRODUCT")); obj.setR55_AMOUNT(rs.getBigDecimal("R55_AMOUNT"));
			obj.setR58_PRODUCT(rs.getString("R58_PRODUCT")); obj.setR58_AMOUNT(rs.getBigDecimal("R58_AMOUNT"));
			obj.setR59_PRODUCT(rs.getString("R59_PRODUCT")); obj.setR59_AMOUNT(rs.getBigDecimal("R59_AMOUNT"));
			obj.setR60_PRODUCT(rs.getString("R60_PRODUCT")); obj.setR60_AMOUNT(rs.getBigDecimal("R60_AMOUNT"));
			return obj;
		}
	}

	class M_CA3ResubSummaryRowMapper implements RowMapper<M_CA3_Resub_Summary_Entity> {
		@Override
		public M_CA3_Resub_Summary_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_CA3_Resub_Summary_Entity obj = new M_CA3_Resub_Summary_Entity();
			obj.setReportDate(rs.getDate("REPORT_DATE"));
			obj.setReportVersion(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR10_PRODUCT(rs.getString("R10_PRODUCT")); obj.setR10_AMOUNT(rs.getBigDecimal("R10_AMOUNT"));
			obj.setR11_PRODUCT(rs.getString("R11_PRODUCT")); obj.setR11_AMOUNT(rs.getBigDecimal("R11_AMOUNT"));
			obj.setR12_PRODUCT(rs.getString("R12_PRODUCT")); obj.setR12_AMOUNT(rs.getBigDecimal("R12_AMOUNT"));
			obj.setR13_PRODUCT(rs.getString("R13_PRODUCT")); obj.setR13_AMOUNT(rs.getBigDecimal("R13_AMOUNT"));
			obj.setR14_PRODUCT(rs.getString("R14_PRODUCT")); obj.setR14_AMOUNT(rs.getBigDecimal("R14_AMOUNT"));
			obj.setR15_PRODUCT(rs.getString("R15_PRODUCT")); obj.setR15_AMOUNT(rs.getBigDecimal("R15_AMOUNT"));
			obj.setR16_PRODUCT(rs.getString("R16_PRODUCT")); obj.setR16_AMOUNT(rs.getBigDecimal("R16_AMOUNT"));
			obj.setR17_PRODUCT(rs.getString("R17_PRODUCT")); obj.setR17_AMOUNT(rs.getBigDecimal("R17_AMOUNT"));
			obj.setR18_PRODUCT(rs.getString("R18_PRODUCT")); obj.setR18_AMOUNT(rs.getBigDecimal("R18_AMOUNT"));
			obj.setR19_PRODUCT(rs.getString("R19_PRODUCT")); obj.setR19_AMOUNT(rs.getBigDecimal("R19_AMOUNT"));
			obj.setR20_PRODUCT(rs.getString("R20_PRODUCT")); obj.setR20_AMOUNT(rs.getBigDecimal("R20_AMOUNT"));
			obj.setR24_PRODUCT(rs.getString("R24_PRODUCT")); obj.setR24_AMOUNT(rs.getBigDecimal("R24_AMOUNT"));
			obj.setR25_PRODUCT(rs.getString("R25_PRODUCT")); obj.setR25_AMOUNT(rs.getBigDecimal("R25_AMOUNT"));
			obj.setR26_PRODUCT(rs.getString("R26_PRODUCT")); obj.setR26_AMOUNT(rs.getBigDecimal("R26_AMOUNT"));
			obj.setR27_PRODUCT(rs.getString("R27_PRODUCT")); obj.setR27_AMOUNT(rs.getBigDecimal("R27_AMOUNT"));
			obj.setR28_PRODUCT(rs.getString("R28_PRODUCT")); obj.setR28_AMOUNT(rs.getBigDecimal("R28_AMOUNT"));
			obj.setR29_PRODUCT(rs.getString("R29_PRODUCT")); obj.setR29_AMOUNT(rs.getBigDecimal("R29_AMOUNT"));
			obj.setR36_PRODUCT(rs.getString("R36_PRODUCT")); obj.setR36_AMOUNT(rs.getBigDecimal("R36_AMOUNT"));
			obj.setR37_PRODUCT(rs.getString("R37_PRODUCT")); obj.setR37_AMOUNT(rs.getBigDecimal("R37_AMOUNT"));
			obj.setR38_PRODUCT(rs.getString("R38_PRODUCT")); obj.setR38_AMOUNT(rs.getBigDecimal("R38_AMOUNT"));
			obj.setR39_PRODUCT(rs.getString("R39_PRODUCT")); obj.setR39_AMOUNT(rs.getBigDecimal("R39_AMOUNT"));
			obj.setR40_PRODUCT(rs.getString("R40_PRODUCT")); obj.setR40_AMOUNT(rs.getBigDecimal("R40_AMOUNT"));
			obj.setR41_PRODUCT(rs.getString("R41_PRODUCT")); obj.setR41_AMOUNT(rs.getBigDecimal("R41_AMOUNT"));
			obj.setR44_PRODUCT(rs.getString("R44_PRODUCT")); obj.setR44_AMOUNT(rs.getBigDecimal("R44_AMOUNT"));
			obj.setR45_PRODUCT(rs.getString("R45_PRODUCT")); obj.setR45_AMOUNT(rs.getBigDecimal("R45_AMOUNT"));
			obj.setR46_PRODUCT(rs.getString("R46_PRODUCT")); obj.setR46_AMOUNT(rs.getBigDecimal("R46_AMOUNT"));
			obj.setR50_PRODUCT(rs.getString("R50_PRODUCT")); obj.setR50_AMOUNT(rs.getBigDecimal("R50_AMOUNT"));
			obj.setR51_PRODUCT(rs.getString("R51_PRODUCT")); obj.setR51_AMOUNT(rs.getBigDecimal("R51_AMOUNT"));
			obj.setR52_PRODUCT(rs.getString("R52_PRODUCT")); obj.setR52_AMOUNT(rs.getBigDecimal("R52_AMOUNT"));
			obj.setR53_PRODUCT(rs.getString("R53_PRODUCT")); obj.setR53_AMOUNT(rs.getBigDecimal("R53_AMOUNT"));
			obj.setR54_PRODUCT(rs.getString("R54_PRODUCT")); obj.setR54_AMOUNT(rs.getBigDecimal("R54_AMOUNT"));
			obj.setR55_PRODUCT(rs.getString("R55_PRODUCT")); obj.setR55_AMOUNT(rs.getBigDecimal("R55_AMOUNT"));
			obj.setR58_PRODUCT(rs.getString("R58_PRODUCT")); obj.setR58_AMOUNT(rs.getBigDecimal("R58_AMOUNT"));
			obj.setR59_PRODUCT(rs.getString("R59_PRODUCT")); obj.setR59_AMOUNT(rs.getBigDecimal("R59_AMOUNT"));
			obj.setR60_PRODUCT(rs.getString("R60_PRODUCT")); obj.setR60_AMOUNT(rs.getBigDecimal("R60_AMOUNT"));
			return obj;
		}
	}

	class M_CA3ResubDetailRowMapper implements RowMapper<M_CA3_Resub_Detail_Entity> {
		@Override
		public M_CA3_Resub_Detail_Entity mapRow(ResultSet rs, int rowNum) throws SQLException {
			M_CA3_Resub_Detail_Entity obj = new M_CA3_Resub_Detail_Entity();
			obj.setReportDate(rs.getDate("REPORT_DATE"));
			obj.setReportVersion(rs.getBigDecimal("REPORT_VERSION"));
			obj.setReportResubDate(rs.getDate("REPORT_RESUBDATE"));
			obj.setReport_frequency(rs.getString("REPORT_FREQUENCY"));
			obj.setReport_code(rs.getString("REPORT_CODE"));
			obj.setReport_desc(rs.getString("REPORT_DESC"));
			obj.setEntity_flg(rs.getString("ENTITY_FLG"));
			obj.setModify_flg(rs.getString("MODIFY_FLG"));
			obj.setDel_flg(rs.getString("DEL_FLG"));
			obj.setR10_PRODUCT(rs.getString("R10_PRODUCT")); obj.setR10_AMOUNT(rs.getBigDecimal("R10_AMOUNT"));
			obj.setR11_PRODUCT(rs.getString("R11_PRODUCT")); obj.setR11_AMOUNT(rs.getBigDecimal("R11_AMOUNT"));
			obj.setR12_PRODUCT(rs.getString("R12_PRODUCT")); obj.setR12_AMOUNT(rs.getBigDecimal("R12_AMOUNT"));
			obj.setR13_PRODUCT(rs.getString("R13_PRODUCT")); obj.setR13_AMOUNT(rs.getBigDecimal("R13_AMOUNT"));
			obj.setR14_PRODUCT(rs.getString("R14_PRODUCT")); obj.setR14_AMOUNT(rs.getBigDecimal("R14_AMOUNT"));
			obj.setR15_PRODUCT(rs.getString("R15_PRODUCT")); obj.setR15_AMOUNT(rs.getBigDecimal("R15_AMOUNT"));
			obj.setR16_PRODUCT(rs.getString("R16_PRODUCT")); obj.setR16_AMOUNT(rs.getBigDecimal("R16_AMOUNT"));
			obj.setR17_PRODUCT(rs.getString("R17_PRODUCT")); obj.setR17_AMOUNT(rs.getBigDecimal("R17_AMOUNT"));
			obj.setR18_PRODUCT(rs.getString("R18_PRODUCT")); obj.setR18_AMOUNT(rs.getBigDecimal("R18_AMOUNT"));
			obj.setR19_PRODUCT(rs.getString("R19_PRODUCT")); obj.setR19_AMOUNT(rs.getBigDecimal("R19_AMOUNT"));
			obj.setR20_PRODUCT(rs.getString("R20_PRODUCT")); obj.setR20_AMOUNT(rs.getBigDecimal("R20_AMOUNT"));
			obj.setR24_PRODUCT(rs.getString("R24_PRODUCT")); obj.setR24_AMOUNT(rs.getBigDecimal("R24_AMOUNT"));
			obj.setR25_PRODUCT(rs.getString("R25_PRODUCT")); obj.setR25_AMOUNT(rs.getBigDecimal("R25_AMOUNT"));
			obj.setR26_PRODUCT(rs.getString("R26_PRODUCT")); obj.setR26_AMOUNT(rs.getBigDecimal("R26_AMOUNT"));
			obj.setR27_PRODUCT(rs.getString("R27_PRODUCT")); obj.setR27_AMOUNT(rs.getBigDecimal("R27_AMOUNT"));
			obj.setR28_PRODUCT(rs.getString("R28_PRODUCT")); obj.setR28_AMOUNT(rs.getBigDecimal("R28_AMOUNT"));
			obj.setR29_PRODUCT(rs.getString("R29_PRODUCT")); obj.setR29_AMOUNT(rs.getBigDecimal("R29_AMOUNT"));
			obj.setR36_PRODUCT(rs.getString("R36_PRODUCT")); obj.setR36_AMOUNT(rs.getBigDecimal("R36_AMOUNT"));
			obj.setR37_PRODUCT(rs.getString("R37_PRODUCT")); obj.setR37_AMOUNT(rs.getBigDecimal("R37_AMOUNT"));
			obj.setR38_PRODUCT(rs.getString("R38_PRODUCT")); obj.setR38_AMOUNT(rs.getBigDecimal("R38_AMOUNT"));
			obj.setR39_PRODUCT(rs.getString("R39_PRODUCT")); obj.setR39_AMOUNT(rs.getBigDecimal("R39_AMOUNT"));
			obj.setR40_PRODUCT(rs.getString("R40_PRODUCT")); obj.setR40_AMOUNT(rs.getBigDecimal("R40_AMOUNT"));
			obj.setR41_PRODUCT(rs.getString("R41_PRODUCT")); obj.setR41_AMOUNT(rs.getBigDecimal("R41_AMOUNT"));
			obj.setR44_PRODUCT(rs.getString("R44_PRODUCT")); obj.setR44_AMOUNT(rs.getBigDecimal("R44_AMOUNT"));
			obj.setR45_PRODUCT(rs.getString("R45_PRODUCT")); obj.setR45_AMOUNT(rs.getBigDecimal("R45_AMOUNT"));
			obj.setR46_PRODUCT(rs.getString("R46_PRODUCT")); obj.setR46_AMOUNT(rs.getBigDecimal("R46_AMOUNT"));
			obj.setR50_PRODUCT(rs.getString("R50_PRODUCT")); obj.setR50_AMOUNT(rs.getBigDecimal("R50_AMOUNT"));
			obj.setR51_PRODUCT(rs.getString("R51_PRODUCT")); obj.setR51_AMOUNT(rs.getBigDecimal("R51_AMOUNT"));
			obj.setR52_PRODUCT(rs.getString("R52_PRODUCT")); obj.setR52_AMOUNT(rs.getBigDecimal("R52_AMOUNT"));
			obj.setR53_PRODUCT(rs.getString("R53_PRODUCT")); obj.setR53_AMOUNT(rs.getBigDecimal("R53_AMOUNT"));
			obj.setR54_PRODUCT(rs.getString("R54_PRODUCT")); obj.setR54_AMOUNT(rs.getBigDecimal("R54_AMOUNT"));
			obj.setR55_PRODUCT(rs.getString("R55_PRODUCT")); obj.setR55_AMOUNT(rs.getBigDecimal("R55_AMOUNT"));
			obj.setR58_PRODUCT(rs.getString("R58_PRODUCT")); obj.setR58_AMOUNT(rs.getBigDecimal("R58_AMOUNT"));
			obj.setR59_PRODUCT(rs.getString("R59_PRODUCT")); obj.setR59_AMOUNT(rs.getBigDecimal("R59_AMOUNT"));
			obj.setR60_PRODUCT(rs.getString("R60_PRODUCT")); obj.setR60_AMOUNT(rs.getBigDecimal("R60_AMOUNT"));
			return obj;
		}
	}

}