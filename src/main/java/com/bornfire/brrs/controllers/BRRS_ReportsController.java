package com.bornfire.brrs.controllers;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.ServletRequestDataBinder;
import org.springframework.web.bind.WebDataBinder;
import java.beans.PropertyEditorSupport;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.bornfire.brrs.dto.ReportLineItemDTO;
import com.bornfire.brrs.entities.M_INT_RATES_NEW_Summary_Entity;
import com.bornfire.brrs.entities.M_LARADV_Resub_Summary_Entity1;
import com.bornfire.brrs.entities.M_LARADV_Resub_Summary_Entity2;
import com.bornfire.brrs.entities.M_LARADV_Resub_Summary_Entity3;
import com.bornfire.brrs.entities.M_LARADV_Resub_Summary_Entity4;
import com.bornfire.brrs.entities.M_LARADV_Resub_Summary_Entity5;
import com.bornfire.brrs.entities.M_LARADV_Summary_Entity1;
import com.bornfire.brrs.entities.M_LARADV_Summary_Entity2;
import com.bornfire.brrs.entities.M_LARADV_Summary_Entity3;
import com.bornfire.brrs.entities.M_LARADV_Summary_Entity4;
import com.bornfire.brrs.entities.M_LARADV_Summary_Entity5;
import com.bornfire.brrs.entities.UserProfileRep;
//import com.bornfire.brrs.services.BRRS_M_SRWA_12A_New_ReportService;
import com.bornfire.brrs.services.*;
import com.bornfire.brrs.services.BRRS_AS_11_ReportService.AS_11_Summary_Entity1;
import com.bornfire.brrs.services.BRRS_EXPOSURES_ReportService.EXPOSURES_Summary_Entity;
import com.bornfire.brrs.services.BRRS_FORMAT_NEW_CPR_ReportService.FORMAT_NEW_CPR_Summary_Entity;
import com.bornfire.brrs.services.BRRS_FSI_ReportService.FSI_Summary_Entity;
import com.bornfire.brrs.services.BRRS_MASTER_ReportService.MASTER_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_CA2_ReportService.M_CA2_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_CA3_ReportService.M_CA3_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_CA3_ReportService.M_CA3_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_CA4_ReportService.M_CA4_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_CA4_ReportService.M_CA4_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_DEP3_ReportService.M_DEP3_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_DEP4_ReportService.M_DEP4_Summary_Entity1;
import com.bornfire.brrs.services.BRRS_M_DEP4_ReportService.M_DEP4_Summary_Entity2;
import com.bornfire.brrs.services.BRRS_M_DEP4_ReportService.M_DEP4_Summary_Entity3;
import com.bornfire.brrs.services.BRRS_Q_FAS_ReportService.Q_FAS_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_FXR_ReportService.M_FXR_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_FXR_ReportService.M_FXR_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_GMIRT_ReportService.M_GMIRT_Detail_Entity;
import com.bornfire.brrs.services.BRRS_M_GMIRT_ReportService.M_GMIRT_RESUB_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_GMIRT_ReportService.M_GMIRT_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_INT_RATES_FCA_ReportService.M_INT_RATES_FCA_RESUB_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_INT_RATES_FCA_ReportService.M_INT_RATES_FCA_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_INT_RATES_ReportService.M_INT_RATES_RESUB_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_INT_RATES_ReportService.M_INT_RATES_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_IRB_ReportService.M_IRB_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_I_S_CA_ReportService.M_I_S_CA_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_LA3_ReportService.M_LA3_Summary_Entity2;
import com.bornfire.brrs.services.BRRS_M_LA4_ReportService.M_LA4_Summary_Entity2;
import com.bornfire.brrs.services.BRRS_M_OR1_ReportService.M_OR1_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_PD_ReportService.M_PD_Manual_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity1;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity2;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity3;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity4;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity5;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity6;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity7;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity8;
import com.bornfire.brrs.services.BRRS_M_RPD_ReportService.M_RPD_Summary_Entity9;
import com.bornfire.brrs.services.BRRS_M_SCI_E_ReportService.M_SCI_E_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SECA_ReportService.M_SECA_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SECA_ReportService.M_SECA_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SECL_ReportService.M_SECL_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SECL_ReportService.M_SECL_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SFINP1_ReportService.M_SFINP1_Summary_Manual_Entity;
import com.bornfire.brrs.services.BRRS_M_SFINP2_ReportService.M_SFINP2_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SIR_ReportService.M_SIR_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SIR_ReportService.M_SIR_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity1;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity2;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity3;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity4;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity5;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity6;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity7;
import com.bornfire.brrs.services.BRRS_M_SRWA_12B_ReportService.M_SRWA_12B_Summary_Entity8;
import com.bornfire.brrs.services.BRRS_M_SRWA_12H_ReportService.M_SRWA_12H_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_SRWA_12H_ReportService.M_SRWA_12H_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_TBS_ReportService.M_TBS_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_TBS_ReportService.M_TBS_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_TOP_100_BORROWER_ReportService.M_TOP_100_BORROWER_Manual_Summary_Entity1;
import com.bornfire.brrs.services.BRRS_M_TOP_100_BORROWER_ReportService.M_TOP_100_BORROWER_Manual_Summary_Entity2;
import com.bornfire.brrs.services.BRRS_M_UNCONS_INVEST_ReportService.M_UNCONS_INVEST_Resub_Summary_Entity;
import com.bornfire.brrs.services.BRRS_M_UNCONS_INVEST_ReportService.M_UNCONS_INVEST_Summary_Entity;
import com.bornfire.brrs.services.BRRS_PL_SCHS_ReportService.PL_SCHS_Summary_Entity;
import com.bornfire.brrs.services.BRRS_Q_BRANCHNET_ReportService.Q_BRANCHNET_Summary_Entity;
import com.bornfire.brrs.services.BRRS_Q_LARADV_ReportService.Q_LARADV_Summary_Entity;
import com.bornfire.brrs.services.BRRS_Q_STAFF_Report_Service.Q_STAFF_Summary_Entity;
import com.bornfire.brrs.services.BRRS_SCH_17_New_Service.SCH_17_Manual_Summary_Entity1;
import com.bornfire.brrs.services.BRRS_SLS_INPUT_SHT_ReportService.SLS_INPUT_SHT_Summary_Entity;

@Controller
@ConfigurationProperties("default")
@RequestMapping(value = "Reports")
public class BRRS_ReportsController {

	private static final Logger logger = LoggerFactory.getLogger(BRRS_ReportsController.class);
	@Autowired
	RegulatoryReportServices regreportServices;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private BRRS_M_AIDP_ReportService AIDPreportService;

	@Autowired
	private BRRS_M_LA2_ReportService LA2reportService;

	@Autowired
	BRRS_M_LA4_ReportService BRRS_M_LA4_ReportService;

	@Autowired
	BRRS_M_LA1_ReportService brrs_M_LA1_ReportService;

	@Autowired
	BRRS_M_IRB_ReportService M_IRB_Service;

	@Autowired
	BRRS_M_LA3_ReportService brrs_M_LA3_ReportService;

	@Autowired
	BRRS_M_LIQ_ReportService brrs_M_LIQ_ReportService;

	@Autowired
	private BRRS_M_PLL_ReportService brrsMpllReportService;

	@Autowired
	private ReportCodeMappingService reportCodeMappingService;

	@Autowired
	BRRS_M_NOSVOS_ReportService BRRS_M_NOSVOS_ReportService;

	@Autowired
	BRRS_MDISB1_ReportService BRRS_MDISB1_ReportService;

	@Autowired
	BRRS_MDISB2_ReportService BRRS_MDISB2_ReportService;

	@Autowired
	BRRS_MDISB3_ReportService BRRS_MDISB3_ReportService;

	@Autowired
	BRRS_Q_LARADV_ReportService BRRS_Q_LARADV_reportservice;

	@Autowired
	BRRS_IRRBB_ADVANCES_ReportService BRRS_IRRBB_ADVANCES_reportservice;

	@Autowired
	BRRS_IRRBB_DEPOSITS_ReportService BRRS_IRRBB_DEPOSITS_reportservice;

	@Autowired
	BRRS_UFCE_ANNEXURE_ReportService BRRS_UFCE_ANNEXURE_reportservice;

	private String pagesize;

	public String getPagesize() {
		return pagesize;
	}

	public void setPagesize(String pagesize) {
		this.pagesize = pagesize;
	}

	DateFormat dateFormat = new SimpleDateFormat("dd-MMM-yyyy");

	// Resubmission List sends version as "null"/"undefined" text for reporting dates that are not
	// resubmitted yet. Treat such values (and blank) as NULL instead of failing with HTTP 400.
	@InitBinder
	public void initBigDecimalBinder(WebDataBinder binder) {
		binder.registerCustomEditor(BigDecimal.class, new PropertyEditorSupport() {
			@Override
			public void setAsText(String text) {
				String v = (text == null) ? "" : text.trim();
				if (v.isEmpty() || "null".equalsIgnoreCase(v) || "undefined".equalsIgnoreCase(v)
						|| "NaN".equalsIgnoreCase(v)) {
					setValue(null);
				} else {
					setValue(new BigDecimal(v));
				}
			}
		});
	}

	// To show the required report at the first stage
	@RequestMapping(value = "{reportid}", method = { RequestMethod.GET, RequestMethod.POST })
	public ModelAndView reportView(@PathVariable("reportid") String reportid,
			@RequestParam(value = "function", required = false) String function,
			@RequestParam("asondate") String asondate, @RequestParam(required = false) String fromdate,
			@RequestParam("todate") String todate, @RequestParam(value = "currency", required = false) String currency,
			@RequestParam(value = "subreportid", required = false) String subreportid,
			@RequestParam(value = "secid", required = false) String secid,
			@RequestParam(value = "dtltype", required = false) String dtltype,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) BigDecimal version,
			@RequestParam(value = "page", required = false) Optional<Integer> page,
			@RequestParam(value = "size", required = false) Optional<Integer> size,
			@RequestParam(value = "reportingTime", required = false) String reportingTime, Model md,
			HttpServletRequest req, BigDecimal srl_no) throws ParseException {

		String userid = (String) req.getSession().getAttribute("USERID");
		String roleid = (String) req.getSession().getAttribute("ROLEID");
		String accesscode = (String) req.getSession().getAttribute("ACCESSCODE");

		int currentPage = page.orElse(0);
		int pageSize = size.orElse(Integer.parseInt(pagesize));
		System.out.println("date" + fromdate);
		// Assigning required Modal Attributes
		md.addAttribute("UserId", userid);
		md.addAttribute("RoleId", roleid);
		md.addAttribute("UserCol", accesscode);
		md.addAttribute("reportid", reportid);
		md.addAttribute("asondate", asondate);
		md.addAttribute("fromdate", fromdate);
		md.addAttribute("todate", todate);
		md.addAttribute("currency", currency);
		md.addAttribute("dtltype", dtltype);
		md.addAttribute("type", type);
		md.addAttribute("version", version);
		md.addAttribute("reportingTime", reportingTime);
		// md.addAttribute("reportTitle", reportServices.getReportName(reportid));

		try {
			asondate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(asondate));
			fromdate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(fromdate));
			todate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(todate));
		} catch (ParseException e) {
			e.printStackTrace();
		}

		ModelAndView mv = new ModelAndView();
		mv = regreportServices.getReportView(reportid, asondate, fromdate, todate, currency, dtltype, subreportid,
				secid, reportingTime, PageRequest.of(currentPage, pageSize), srl_no, userid, type, version, req, md);

		return mv;

	}

	@RequestMapping(value = "{reportid}/Details", method = RequestMethod.GET)
	public ModelAndView reportDetail(@PathVariable("reportid") String reportid,
			@RequestParam(value = "instancecode", required = false) String instancecode,
			@RequestParam(value = "filter", required = false) String filter, @RequestParam("asondate") String asondate,
			@RequestParam("fromdate") String fromdate, @RequestParam("todate") String todate,
			@RequestParam("currency") String currency, @RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "subreportid", required = false) String subreportid,
			@RequestParam(value = "secid", required = false) String secid,
			@RequestParam(value = "dtltype", required = false) String dtltype,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size,
			@RequestParam(value = "reportingTime", required = false) String reportingTime, HttpServletRequest req,
			Model md) {

		md.addAttribute("reportid", reportid);
		md.addAttribute("asondate", asondate);
		md.addAttribute("fromdate", fromdate);
		md.addAttribute("todate", todate);
		md.addAttribute("filter", filter);
		md.addAttribute("currency", currency);
		md.addAttribute("dtltype", dtltype);
		md.addAttribute("reportingTime", reportingTime);
		md.addAttribute("type", type);
		md.addAttribute("version", version);
		// md.addAttribute("instancecode", Integer.parseInt(instancecode));
		// md.addAttribute("reportTitle", reportServices.getReportName(reportid));
		md.addAttribute("displaymode", "detail");

		try {
			asondate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(asondate));
			fromdate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(fromdate));
			todate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(todate));
		} catch (ParseException e) {
			e.printStackTrace();
		}

		// logger.info("Getting ModelandView :" + reportid);
		ModelAndView mv = regreportServices.getReportDetails(reportid, instancecode, asondate, fromdate, todate,
				currency, reportingTime, dtltype, subreportid, secid, PageRequest.of(page, size), filter, type, version,
				req, md);

		return mv;
	}

	@RequestMapping(value = "downloadExcel", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<ByteArrayResource> BRFDownload(HttpServletResponse response,
			@RequestParam("reportid") String reportid, @RequestParam("asondate") String asondate,
			@RequestParam("fromdate") String fromdate, @RequestParam("todate") String todate,
			@RequestParam("currency") String currency, @RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(value = "version", required = false) String versionBD,
			@RequestParam(value = "subreportid", required = false) String subreportid,
			@RequestParam(value = "secid", required = false) String secid,
			@RequestParam(value = "dtltype", required = false) String dtltype,
			@RequestParam(value = "reportingTime", required = false) String reportingTime,
			@RequestParam(value = "filename", required = false) String filename,
			@RequestParam(value = "instancecode", required = false) String instancecode,
			@RequestParam(value = "filter", required = false) String filter)
			throws SQLException, FileNotFoundException {

		response.setContentType("application/octet-stream");

		BigDecimal version = null;

		if (versionBD != null) {
			versionBD = versionBD.trim();
			if (!versionBD.isEmpty() && !"null".equalsIgnoreCase(versionBD)
					&& !"undefined".equalsIgnoreCase(versionBD)) {
				version = new BigDecimal(versionBD);
			}
		}

		try {
			asondate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(asondate));
			fromdate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(fromdate));
			todate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(todate));
		} catch (ParseException e) {
			e.printStackTrace();
		}
		try {
			System.out.println("came to controller");
			byte[] excelData = regreportServices.getDownloadFile(reportid, filename, asondate, fromdate, todate,
					currency, subreportid, secid, dtltype, reportingTime, instancecode, filter, type, format, version);

			if (excelData == null || excelData.length == 0) {
				logger.warn("Controller: Service returned no data. Responding with 204 No Content.");
				return ResponseEntity.noContent().build();
			}

			ByteArrayResource resource = new ByteArrayResource(excelData);

			HttpHeaders headers = new HttpHeaders();

			// ✅ FIX: Don't add .xlsx again - filename already has it
			// Just ensure filename has .xlsx, but if it already does, don't add another
			if (filename != null && !filename.toLowerCase().endsWith(".xlsx")) {
				filename = filename + ".xlsx";
			}
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);

			logger.info("Controller: Sending file '{}' to client ({} bytes).", filename, excelData.length);
			return ResponseEntity.ok().headers(headers).contentLength(excelData.length)
					.contentType(MediaType.parseMediaType("application/vnd.ms-excel")).body(resource);

		} catch (Exception e) {
			logger.error("Controller ERROR: A critical error occurred during file generation.", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	@RequestMapping(value = "/{reportId}/downloadSummaryPdf", method = RequestMethod.GET)
	public void downloadSummaryPdf(HttpServletResponse response, @PathVariable("reportId") String reportId,
			@RequestParam("todate") String todate, @RequestParam("fromdate") String fromdate) {

		logger.info("{} downloadSummaryPdf called — todate={} fromdate={}", reportId, todate, fromdate);

		try {
			// Convert dates from dd/MM/yyyy → dd-MMM-yyyy if needed
			try {
				fromdate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(fromdate));
				todate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(todate));
			} catch (ParseException e) {
				logger.info("{} dates already in correct format, keeping as-is: {}", reportId, todate);
			}
			String templateName = reportId + ".xlsx";
			// Step 1: Get PDF bytes via centralized service
			byte[] pdfBytes = regreportServices.getPdfDownloadFile(reportId, // reportId — matches case "M_IS" in
																				// getPdfDownloadFile
					templateName, // template filename
					null, // asondate
					fromdate, todate, "PULA", // currency
					null, // subreportid
					null, // secid
					null, // dtltype
					null, // reportingTime
					null, // instancecode
					null // filter
			);

			if (pdfBytes == null || pdfBytes.length == 0) {
				logger.warn("{} downloadSummaryPdf: no data / PDF generation returned empty", reportId);
				response.setStatus(HttpServletResponse.SC_NO_CONTENT);
				return;
			}

			// Step 2: Stream PDF to browser
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"" + reportId + ".pdf\"");
			response.setContentLength(pdfBytes.length);

			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}

		} catch (Exception e) {
			logger.error(reportId + "downloadSummaryPdf ERROR", e);
			response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
		}
	}

	@RequestMapping(value = "/{reportId}/emailDownloadSummaryPdf", method = RequestMethod.GET)
	public void emailDownloadSummaryPdf(HttpServletResponse response, @PathVariable("reportId") String reportId,
			@RequestParam("todate") String todate, @RequestParam("fromdate") String fromdate) {

		logger.info("{} emailDownloadSummaryPdf called — todate={} fromdate={}", reportId, todate, fromdate);

		try {
			// Convert dates from dd/MM/yyyy → dd-MMM-yyyy if needed
			try {
				fromdate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(fromdate));
				todate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(todate));
			} catch (ParseException e) {
				logger.info("{} dates already in correct format, keeping as-is: {}", reportId, todate);
			}
			String templateName = "EMAIL_" + reportId + ".xlsx";
			// Step 1: Get PDF bytes via centralized service
			byte[] pdfBytes = regreportServices.getEmailPdfDownloadFile(reportId, // reportId — matches case "M_IS" in
																					// getPdfDownloadFile
					templateName, // template filename
					null, // asondate
					fromdate, todate, "PULA", // currency
					null, // subreportid
					null, // secid
					null, // dtltype
					null, // reportingTime
					null, // instancecode
					null // filter
			);

			if (pdfBytes == null || pdfBytes.length == 0) {
				logger.warn("EMAIL_{} downloadSummaryPdf: no data / PDF generation returned empty", reportId);
				response.setStatus(HttpServletResponse.SC_NO_CONTENT);
				return;
			}

			// Step 2: Stream PDF to browser
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"EMAIL_" + reportId + ".pdf\"");
			response.setContentLength(pdfBytes.length);

			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}

		} catch (Exception e) {
			logger.error(reportId + "emailDownloadSummaryPdf ERROR", e);
			response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
		}
	}

	@RequestMapping(value = "downloaddetailExcel", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<ByteArrayResource> detailDownload(HttpServletResponse response,
			@RequestParam("jobId") String jobId, @RequestParam("filename") String filename,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "todate", required = false) String todate)
			throws SQLException, FileNotFoundException {

		System.out.println("🔵 [CONTROLLER] DETAIL DOWNLOAD CALLED");
		System.out.println("JobId Passed = " + jobId);
		System.out.println("Filename Passed = " + filename);
		System.out.println("TYPE Passed = " + type);
		System.out.println("VERSION Passed = " + version);
		System.out.println("TODATE Passed = " + todate);

		response.setContentType("application/octet-stream");

		try {
			byte[] excelData = null;

			excelData = regreportServices.getReport(jobId);
			;

			if (excelData == null || excelData.length == 0) {
				logger.warn("Controller: Service returned no data. Responding with 204 No Content.");
				return ResponseEntity.noContent().build();
			}

			ByteArrayResource resource = new ByteArrayResource(excelData);

			HttpHeaders headers = new HttpHeaders();
			filename = filename + ".xls";
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);

			logger.info("Controller: Sending file '{}' to client ({} bytes).", filename, excelData.length);
			return ResponseEntity.ok().headers(headers).contentLength(excelData.length)
					.contentType(MediaType.parseMediaType("application/vnd.ms-excel")).body(resource);

		} catch (Exception e) {
			logger.error("Controller ERROR: A critical error occurred during file generation.", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	@RequestMapping(value = "/startreport", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody // forces raw text instead of HTML view
	public String startReport(@RequestParam String filename, @RequestParam("fromdate") String fromdate,
			@RequestParam("todate") String todate, @RequestParam String currency,
			@RequestParam("dtltype") String dtltype, @RequestParam("type") String type,
			@RequestParam(value = "version", required = false) String version) {
		String jobId = UUID.randomUUID().toString();
		System.out.println("jobid" + jobId);
		logger.info("Getting Inside startreport");
		regreportServices.generateReportAsync(jobId, filename, fromdate, todate, dtltype, type, currency, version);
		// RT_SLSServices.generateReportAsync(jobId, filename, reportdate,
		// currency,version);
		return jobId;
	}

	@RequestMapping(value = "/checkreport", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody // forces raw text instead of HTML view
	public ResponseEntity<String> checkReport(@RequestParam String jobId) {
		byte[] report = regreportServices.getReport(jobId);
		// System.out.println("Report generation completed for: " + jobId);
		if (report == null) {
			return ResponseEntity.ok("PROCESSING");
		}
		if (report.length == 0) {
			return ResponseEntity.ok("ERROR");
		}

		return ResponseEntity.ok("READY");

	}

	@RequestMapping(value = "/AIDPupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateLA4(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_AIDP_ReportService.BRRS_M_AIDP_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_AIDP_ReportService.BRRS_M_AIDP_Summary_Entity2 request2,
			@ModelAttribute BRRS_M_AIDP_ReportService.BRRS_M_AIDP_Summary_Entity3 request3,
			@ModelAttribute BRRS_M_AIDP_ReportService.BRRS_M_AIDP_Summary_Entity4 request4) {
		try {

			// set date into all 4 entities
			if (asondate != null) {
				request1.setREPORT_DATE(asondate);
				request2.setREPORT_DATE(asondate);
				request3.setREPORT_DATE(asondate);
				request4.setREPORT_DATE(asondate);
			}

			// call services
			AIDPreportService.updateReport(request1);
			AIDPreportService.updateReport2(request2);
			AIDPreportService.updateReport3(request3);
			AIDPreportService.updateReport4(request4);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@PostMapping("/updateReport")
	public ResponseEntity<String> updateReportM_LA4(
			@RequestParam("asondate") @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			HttpServletRequest request) {

		try {

			System.out.println("Came to single controller. Date : " + asondate);

			// Fixed entity instance (RESUB archival routing removed)
			M_LA4_Summary_Entity2 entityInstance = new M_LA4_Summary_Entity2();

			// Bind all request parameters to entity
			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);
			binder.bind(request);

			// Set REPORT_DATE dynamically
			entityInstance.setREPORT_DATE(asondate);

			System.out.println("Entity Created : " + entityInstance.getClass().getSimpleName());
			System.out.println("REPORT_DATE Set : " + asondate);

			// Call service method
			BRRS_M_LA4_ReportService.updateReport(entityInstance);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			System.err.println("===== M_LA4 CONTROLLER ERROR =====");
			e.printStackTrace();

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}

			System.err.println("ROOT CAUSE : " + root.getMessage());

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + root.getMessage());
		}
	}

	@RequestMapping(value = "/M_IRBupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_IRB_Summary_Entity request1) {
		try {
			System.out.println("Came to single MIRB Update controller");

			// set date into all 3 entities
			request1.setReportDate(asondate);

			// call services
			M_IRB_Service.MIRBUpdate(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// Resubmission (entry: YES = Modify only, NO = Regenerate). The Maker-Checker endpoint above is not touched.
	@RequestMapping(value = "/UpdateM_IRB_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateIRBReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute M_IRB_Summary_Entity request1) {
		try {
			System.out.println("Came to M_IRB Resub controller: type=" + type + ", version=" + version + ", entry=" + entry);
			request1.setReportDate(asondate);
			ResponseEntity<?> result = M_IRB_Service.updateResubReport(request1, version, entry);
			return ResponseEntity.status(result.getStatusCode()).body(String.valueOf(result.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/updateReportMDISB1", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateAllReports(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute MDISB1_Summary_Entity_Manual request1
	 * 
	 * ) { try {
	 * 
	 * // set date into all 4 entities request1.setReport_date(asondate);
	 * 
	 * // call services BRRS_MDISB1_ReportService.updateReport(request1);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed: " + e.getMessage()); } }
	 */
	@Autowired
	private BRRS_M_UNCONS_INVEST_ReportService UNCreportService;

	@RequestMapping(value = "/UNCupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateUNCAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_UNCONS_INVEST_Summary_Entity request1) {

		try {
			System.out.println("Came to single controller");

			request1.setReport_date(asondate);

			UNCreportService.updateReport(request1);
			UNCreportService.updateReport2(request1);
			UNCreportService.updateReport3(request1);
			UNCreportService.updateReport4(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UNCResubupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_UNCONS_INVEST_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			if (asondate != null) {

				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			UNCreportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_CA2_ReportService brrs_m_ca2_reportservice;

	@RequestMapping(value = "/MCA2updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute M_CA2_Summary_Entity request1) {
		try {
			System.out.println(
					"Came to MCA2updateAll controller: type=" + type + ", version=" + version + ", entry=" + entry);

			// set date into entities
			request1.setReport_date(asondate);
			if (version != null && !version.isEmpty()) {
				request1.setReport_version(version);
			}

			// call services
			ResponseEntity<?> response = brrs_m_ca2_reportservice.updateReport(request1, type, version, entry);

			return ResponseEntity.status(response.getStatusCode()).body(String.valueOf(response.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_TOP_100_BORROWER_ReportService M_TOP_100_BORROWER_ReportService;

	@RequestMapping(value = "/M_TOP_100_BORROWERupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_TOP_100_BORROWER_Manual_Summary_Entity1 request1,
			@ModelAttribute M_TOP_100_BORROWER_Manual_Summary_Entity2 request2, HttpServletRequest req

	) {
		try {
			System.out.println("Came to single controller. M_TOP_100_BORROWER Date : " + asondate);

			// Checkers verify; they must not submit modifications
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userid != null ? userProfileRep.getUserRole(userid) : null;
			if (isCheckerOnly(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Checker cannot modify M_TOP_100_BORROWER. Current role: " + role);
			}
			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			// set date into entities
			request1.setReport_date(asondate);
			request2.setReport_date(asondate);

			// Maker submit: both manual tables go to their MOD tables in ONE transaction;
			// the live tables are updated only when the Checker verifies.
			boolean submitted = M_TOP_100_BORROWER_ReportService.updateReportForChecker(request1, request2);

			if (!submitted) {
				return ResponseEntity.ok("No changes were made.");
			}
			return ResponseEntity.ok("Modification saved. Pending Checker verification.");
		} catch (Exception e) {
			e.printStackTrace();

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + root.getMessage());
		}
	}

	@Autowired
	private BRRS_M_MRC_ReportService brrs_m_mrc_reportservice;

	@RequestMapping(value = "/MMRCupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute BRRS_M_MRC_ReportService.M_MRC_Summary_Entity request1
	) {
		try {
			System.out.println("Came to single controller");
			// set date into entities
			request1.setReportDate(asondate);

			// Resubmission: entry YES = Modify only, NO = Regenerate (Maker-Checker is not used here)
			if ("RESUB".equalsIgnoreCase(type)) {
				ResponseEntity<?> result = brrs_m_mrc_reportservice.updateResubReport(request1, version, entry);
				return ResponseEntity.status(result.getStatusCode()).body(String.valueOf(result.getBody()));
			}

			// Normal flow (unchanged): Maker saves into the MOD table for Checker approval
			brrs_m_mrc_reportservice.updateReport(request1);
			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}
	@Autowired
	private BRRS_M_LIQGAP_ReportService brrs_m_liqgap_reportservice;

	@RequestMapping(value = "/LIQGAPupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
@ResponseBody
public ResponseEntity<String> updateAllReports(
		@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
		@RequestParam(value = "type", required = false) String type,
		@RequestParam(value = "version", required = false) String version,
		@RequestParam(value = "entry", required = false) String entry,
		@ModelAttribute BRRS_M_LIQGAP_ReportService.M_LIQGAP_Manual_Summary_Entity request1,
		HttpServletRequest req) {
	try {
		String userid = (String) req.getSession().getAttribute("USERID");
		String role = userProfileRep.getUserRole(userid);

		// MAN / ADMIN allowed - a Manager acts as both Maker and Checker
		if (!isMaker(role)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN)
					.body("Only Maker (or MAN/ADMIN) can submit M_LIQGAP modifications. Current role: " + role);
		}

		if (asondate == null) {
			return ResponseEntity.badRequest().body("asondate is required.");
		}

		// Resubmission: only the latest version of the report date may be modified
		if ("RESUB".equalsIgnoreCase(type)) {
			ResponseEntity<?> result = brrs_m_liqgap_reportservice.updateResubReport(asondate, version, entry, req);
			return ResponseEntity.status(result.getStatusCode()).body(String.valueOf(result.getBody()));
		}

		System.out.println("Came to LIQGAPupdateAll (MAKER) for date: " + asondate);
		request1.setReportDate(asondate);

		boolean submitted = brrs_m_liqgap_reportservice.updateReport(request1);

		if (!submitted) {
			return ResponseEntity.ok("No changes detected — nothing sent for Checker approval.");
		}
		return ResponseEntity.ok("Modified successfully — pending Checker approval.");
	} catch (Exception e) {
		e.printStackTrace();
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
	}
}

	@RequestMapping(value = "/verifyAuditLIQGAP", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditLIQGAP(@RequestParam("auditId") Long auditId, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_LIQGAP. Current role: " + role);
			}

			System.out.println("Came to verifyAuditLIQGAP (CHECKER) for auditId=" + auditId + ", role=" + role);

			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_SRWA_12D_ReportService SRWA12DreportService;

	@RequestMapping(value = "/SRWA12DupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_SRWA_12D_ReportService.M_SRWA_12D_Summary_Entity request1 // ✅ Use fully qualified
																								// name

	) {
		try {
			System.out.println("Came to single controller");
			if (asondate != null) {
				request1.setReport_date(asondate);
			}

			// call services
			SRWA12DreportService.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_CA6_ReportService BRRS_M_CA6_ReportService;

	@RequestMapping(value = "/MCA6updateAll", method = RequestMethod.POST)
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute BRRS_M_CA6_ReportService.M_CA6_Summary_Entity1 summary1,
			@ModelAttribute BRRS_M_CA6_ReportService.M_CA6_Detail_Entity1 detail1,

			@ModelAttribute BRRS_M_CA6_ReportService.M_CA6_Summary_Entity2 summary2,
			@ModelAttribute BRRS_M_CA6_ReportService.M_CA6_Detail_Entity2 detail2) {
		try {
			System.out.println("Came to CA6 UPDATE single controller");
			System.out.println(type);

			// set date into all entities
			if (asondate != null) {
				if (summary1 != null) {
					summary1.setReportDate(asondate);
				}
				if (detail1 != null) {
					detail1.setReportDate(asondate);
				}
				if (summary2 != null) {
					summary2.setReportDate(asondate);
				}
				if (detail2 != null) {
					detail2.setReportDate(asondate);
				}
			}

			// call services
			BRRS_M_CA6_ReportService.updateReport(summary1, summary2);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_SRWA_12C_ReportService BRRS_M_SRWA_12C_reportservice;

	@RequestMapping(value = "/M_SRWA_12Cupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_SRWA_12C_ReportService.M_SRWA_12C_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			if (asondate != null) {
				request.setReport_date(asondate);
			}

			// call services
			BRRS_M_SRWA_12C_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_SRWA_12C_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_SRWA_12C_ReportService.M_SRWA_12C_RESUB_Summary_Entity request,
			HttpServletRequest req) {

		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				// Set the asondate into the entity
				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// Call service to create a new versioned row
			BRRS_M_SRWA_12C_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @Autowired private BRRS_M_CA3_ReportService CA3reportService;
	 * 
	 * @RequestMapping(value = "/CA3updateAll", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateAllReports(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_CA3_Summary_Entity request1
	 * 
	 * ) { try { System.out.println("Came to single controller");
	 * 
	 * // set date into all 4 entities request1.setREPORT_DATE(asondate);
	 * 
	 * // call services CA3reportService.updateReport(request1);
	 * CA3reportService.updateReport2(request1);
	 * CA3reportService.updateReport3(request1);
	 * CA3reportService.updateReport4(request1);
	 * CA3reportService.updateReport5(request1);
	 * CA3reportService.updateReport6(request1);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed: " + e.getMessage()); } }
	 */
	/*
	 * @RequestMapping(value = "/UpdateM_CA3_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_CA3_Summary_Entity request, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setREPORT_DATE(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getREPORT_DATE()); }
	 * 
	 * // Call service to create a new versioned row
	 * CA3reportService.updateReportResub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	private BRRS_M_SRWA_12G_ReportService BRRS_M_SRWA_12G_reportservice;

	// =========================================================
	// M_SRWA_12G — MAKER (writes into BRRS_M_SRWA_12G_MOD_SUMMARYTABLE only)
	// =========================================================
	@RequestMapping(value = "/M_SRWA_12GupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_SRWA_12G_ReportService.M_SRWA_12G_Summary_Entity request, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ MAKER gate — MAN/ADMIN allowed as dual-role
			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_SRWA_12G modifications. Current role: " + role);
			}

			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("came to M_SRWA_12G maker controller, asondate=" + asondate + ", role=" + role);

			request.setREPORT_DATE(asondate);

			// ⚠️ Writes ONLY to BRRS_M_SRWA_12G_MOD_SUMMARYTABLE. Live tables untouched.
			BRRS_M_SRWA_12G_reportservice.updateReport(request);

			return ResponseEntity.ok("Modification saved. Pending Checker verification.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	// =========================================================
	// M_SRWA_12G — CHECKER (by auditId) → routes through AuditService
	// ── RECOMMENDED path (single source of truth) ──
	// =========================================================
	@RequestMapping(value = "/verifyAuditSRWA12G", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditSRWA12G(@RequestParam("auditId") Long auditId, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ CHECKER gate — MAN/ADMIN allowed
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_SRWA_12G. Current role: " + role);
			}

			System.out.println("came to verifyAuditSRWA12G (CHECKER) for auditId=" + auditId + ", role=" + role);

			// Dispatches to AuditService.transferMSRWA12GData(auditRecord)
			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/approveSRWA12G", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveSRWA12G(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ CHECKER gate — MAN/ADMIN allowed
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can approve M_SRWA_12G. Current role: " + role);
			}
			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("came to approveSRWA12G (CHECKER) for date: " + asondate + ", role=" + role);

			// ⚠️ Requires BRRS_M_SRWA_12G_ReportService.approveReport(Date)
			BRRS_M_SRWA_12G_reportservice.approveReport(asondate);

			return ResponseEntity.ok("Approved successfully — MOD values transferred to live tables.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approval Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// M_SRWA_12G — RESUB (unchanged; bypasses maker-checker)
	// =========================================================
	@RequestMapping(value = "/UpdateM_SRWA_12G_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(required = false) String type,
			@ModelAttribute BRRS_M_SRWA_12G_ReportService.M_SRWA_12G_Resub_Summary_Entity request,
			HttpServletRequest req) {

		try {
			System.out.println("Came to M_SRWA_12G Resub Controller");

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BRRS_M_SRWA_12G_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_SRWA_12G Resubmission Update Failed : " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_SCI_E_ReportService brrs_m_sci_e_reportservice;

	@RequestMapping(value = "/M_SCI_EupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_SCI_E_Summary_Entity request) {
		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);
			// call services
			brrs_m_sci_e_reportservice.updateReport(request);

			return ResponseEntity.ok(" Modified Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_I_S_CA_ReportService brrs_m_i_s_ca_reportservice;

	@RequestMapping(value = "/M_I_S_CAupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_I_S_CA_Summary_Entity request) {
		try {
			System.out.println("came to M_I_S_CA controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);
			// call services
			brrs_m_i_s_ca_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_CAP_RATIO_BUFFER_ReportService cap_ratio_buffer_reportservice;

	@RequestMapping(value = "/CAP_RATIO_BUFFERupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_CAP_RATIO_BUFFER_ReportService.CAP_RATIO_BUFFER_Summary_Entity request) {
		try {
			System.out.println("came to CAP_RATIO_BUFFER controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);
			// call services
			cap_ratio_buffer_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_SFINP2_ReportService brrs_M_SFINP2_reportservice;

	@RequestMapping(value = "/M_SFIN_P2updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports_M_SFINP2(
			@RequestParam(value = "asondate", required = false) String asondateStr,
			@RequestParam(value = "todate", required = false) String todateStr,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute M_SFINP2_Summary_Entity request, HttpServletRequest req) {

		try {
			System.out.println("came to M_SFIN_P2updateAll controller: type=" + type + ", version=" + version
					+ ", entry=" + entry + ", asondate=" + asondateStr);

			Date parsedDate = null;
			String dateStr = (asondateStr != null && !asondateStr.trim().isEmpty()) ? asondateStr : todateStr;
			if (dateStr == null || dateStr.trim().isEmpty()) {
				dateStr = req.getParameter("asondate");
			}
			if (dateStr != null && !dateStr.trim().isEmpty()) {
				String[] patterns = { "dd/MM/yyyy", "dd-MMM-yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(dateStr.trim());
						break;
					} catch (Exception ignored) {
					}
				}
			}

			if (parsedDate != null) {
				request.setREPORT_DATE(parsedDate);
			}

			if (version != null && !version.isEmpty()) {
				try {
					request.setREPORT_VERSION(new BigDecimal(version));
				} catch (Exception ex) {
				}
			}

			// call services
			ResponseEntity<?> response = brrs_M_SFINP2_reportservice.updateReport(request, type, version, entry);

			return ResponseEntity.status(response.getStatusCode()).body(String.valueOf(response.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

//	@Autowired
//	BRRS_BASEL_III_COM_EQUITY_DISC_ReportService b_III_cetd_ReportService;
//
//	@RequestMapping(value = "/B_III_CETDupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateReport(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//			@ModelAttribute BASEL_III_COM_EQUITY_DISC_Summary_Entity request) {
//		try {
//			System.out.println("came to single controller");
//
//			// ✅ set the asondate into entity
//			request.setReport_date(asondate);
//			// call services
//			b_III_cetd_ReportService.updateReport(request);
//
//			return ResponseEntity.ok(" Modified Successfully");
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
//		}
//	}

	@Autowired
	BRRS_BASEL_III_COM_EQUITY_DISC_ReportService b_III_cetd_ReportService;

	@RequestMapping(value = "/B_III_CETDupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_BASEL_III_COM_EQUITY_DISC_ReportService.BASEL_III_COM_EQUITY_DISC_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			request.setReport_date(asondate);

			b_III_cetd_ReportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_OR1_ReportService M_OR1_service;

	// =========================================================
	// MAKER: Save edits to MOD table
	// =========================================================
	@RequestMapping(value = "/M_OR1updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_OR1_Summary_Entity request1) {

		try {
			System.out.println("Came to M_OR1 maker controller");
			request1.setReport_date(asondate);
			M_OR1_service.updateReport(request1);
			return ResponseEntity.ok("Modification saved. Pending checker verification."); // ⬅️ message updated
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// RESUB: Unchanged (bypasses maker-checker)
	// =========================================================
	@RequestMapping(value = "/UpdateM_OR1_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_OR1_ReportService.M_OR1_Resub_Summary_Entity request, HttpServletRequest req) {

		try {
			System.out.println("Came to M_OR1 Resub Controller");
			if (asondate != null) {
				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}
			M_OR1_service.updateResubReport(request);
			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_CA4_ReportService brrs_m_ca4_reportservice;

	// ─────────────────────────────────────────────────────────
	// MAKER — submit edits (goes into BRRS_M_CA4_MOD_SUMMARYTABLE)
	// ─────────────────────────────────────────────────────────
	@RequestMapping(value = "/M_CA4update", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_CA4_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);

			// call services → routes to MOD table (Maker-Checker step 1)
			brrs_m_ca4_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// ─────────────────────────────────────────────────────────
	// CHECKER — approve pending MOD row (NEW)
	// Promotes MOD → LIVE (Summary + Detail), marks MOD as approved
	// ─────────────────────────────────────────────────────────
	@RequestMapping(value = "/M_CA4/approve", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveMCA4(
			@RequestParam("asondate") @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			HttpServletRequest request) {

		try {
			System.out.println("Came to M_CA4 approve controller. asondate = " + asondate);

			brrs_m_ca4_reportservice.approveReport(asondate);

			return ResponseEntity.ok("Approved Successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approve Failed: " + e.getMessage());
		}
	}

	// ─────────────────────────────────────────────────────────
	// RESUB — unchanged (bypasses MOD; goes to RESUB + ARCHIVAL)
	// ─────────────────────────────────────────────────────────
	@RequestMapping(value = "/UpdateM_CA4_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_CA4_Resub_Summary_Entity request, HttpServletRequest req) {

		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				// Set the asondate into the entity
				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// Call service to create a new versioned row
			brrs_m_ca4_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	
	
	@Autowired
	private BRRS_M_LA3_ReportService LA3reportService;

	@RequestMapping(value = "/LA3updateAll", method = {
	        RequestMethod.GET, RequestMethod.POST
	})
	@ResponseBody
	public ResponseEntity<String> updateLA3AllReports(

	        @RequestParam(value = "asondate", required = false)
	        @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

	        @RequestParam(value = "todate", required = false) String todate,

	        @RequestParam(value = "type", required = false) String type,

	        @RequestParam(value = "version", required = false) String version,

	        @ModelAttribute M_LA3_Summary_Entity2 request) {

	    try {

	        System.out.println("==================================");
	        System.out.println("M_LA3 SINGLE UPDATE CONTROLLER");
	        System.out.println("Report Date : " + asondate);
	        System.out.println("To Date : " + todate);
	        System.out.println("Type : " + type);
	        System.out.println("Received Version Parameter : " + version);
	        System.out.println("Entity Version Before : " + request.getREPORT_VERSION());
	        System.out.println("==================================");

	        // ==========================================
	        // 1. GET REPORT DATE
	        // ==========================================

	        if (asondate == null && todate != null
	                && !todate.trim().isEmpty()) {

	            asondate = new SimpleDateFormat("dd/MM/yyyy").parse(todate);
	        }

	        if (asondate == null) {

	            return ResponseEntity.badRequest()
	                    .body("Report date is missing.");
	        }

	        // ==========================================
	        // 2. SET REPORT DATE
	        // ==========================================

	        request.setREPORT_DATE(asondate);

	        // ==========================================
	        // 3. VALIDATE REPORT TYPE
	        // ==========================================

	        if (type == null || type.trim().isEmpty()) {
	            type = "BRRS";
	        }

	        // ==========================================
	        // 4. RESUB VERSION HANDLING
	        // ==========================================

	        if ("RESUB".equalsIgnoreCase(type)) {

	            // First use explicitly received version parameter
	            if (version != null && !version.trim().isEmpty()) {

	                request.setREPORT_VERSION(
	                        new BigDecimal(version.trim())
	                );

	            } else if (request.getREPORT_VERSION() == null) {

	                return ResponseEntity.badRequest()
	                        .body("RESUB Report Version is missing.");
	            }

	            System.out.println("Final RESUB Version : "
	                    + request.getREPORT_VERSION());
	        }

	        // ==========================================
	        // 5. CALL SINGLE SERVICE METHOD
	        // ==========================================

	        LA3reportService.updateReport(request, type);

	        // ==========================================
	        // 6. SUCCESS RESPONSE
	        // ==========================================

	        if ("RESUB".equalsIgnoreCase(type)) {

	            return ResponseEntity.ok(
	                    "Resubmission Updated Successfully");

	        } else {

	            return ResponseEntity.ok(
	                    "Modified Successfully. Record sent for Checker Approval.");
	        }

	    } catch (Exception e) {

	        e.printStackTrace();

	        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	                .body("Update Failed: " + e.getMessage());
	    }
	}
	


	@Autowired
	private RegulatoryReportServices regulatoryReportServices;

	/*
	 * @RequestMapping(value = "/getReportDataByCode", method = RequestMethod.GET)
	 * 
	 * @ResponseBody public List<ReportLineItemDTO>
	 * getReportDataByCode(@RequestParam("reportCode") String reportCode) throws
	 * Exception {
	 * 
	 * System.out.println("Controller received request for report code = " +
	 * reportCode);
	 * 
	 * return regulatoryReportServices.getReportDataByCode(reportCode); }
	 */

	@GetMapping("/getReportDataByCode")
	@ResponseBody
	public List<ReportLineItemDTO> getReportDataByCode(@RequestParam("reportCode") String reportCode) {
		System.out.println("Controller received request for report code: " + reportCode);
		System.out.println("reportCodeMappingService object: " + reportCodeMappingService);

		try {
			List<ReportLineItemDTO> data = reportCodeMappingService.getReportDataByCode(reportCode);
			System.out.println("Service call succeeded, records fetched: " + data.size());
			return data;
		} catch (Exception e) {
			System.err.println("Error fetching report data for " + reportCode + ": " + e.getMessage());
			return Collections.emptyList();
		} finally {
			System.out.println("Controller finished processing request for report code: " + reportCode);
		}
	}

	@Autowired
	BRRS_M_LIQ_ReportService brrs_m_liq_reportservice;

	@PostMapping("/M_LIQupdateAll")
	public ResponseEntity<String> updateReport1(
			@RequestParam("asondate") @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam("type") String type, HttpServletRequest request) {

		try {

			System.out.println("Came to single controller. Type : " + type + " Date : " + asondate);

			boolean isResub = "RESUB".equalsIgnoreCase(type);

			Object entityInstance = isResub ? new BRRS_M_LIQ_ReportService.M_LIQ_Archival_Manual_Summary_Entity()
					: new BRRS_M_LIQ_ReportService.M_LIQ_Manual_Summary_Entity();

			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);

			binder.bind(request);

			// Set Report Date
			Method setDateMethod = entityInstance.getClass().getMethod("setReport_date", Date.class);

			setDateMethod.invoke(entityInstance, asondate);

			System.out.println("Entity Created : " + entityInstance.getClass().getSimpleName());

			brrs_m_liq_reportservice.updateReport(entityInstance, type);

			if (isResub) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + root.getMessage());
		}
	}

//	@Autowired
//	BRRS_M_LIQ_ReportService brrs_m_liq_reportservice;
//
//	@RequestMapping(value = "/M_LIQupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateAllReports(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//
//			@ModelAttribute M_LIQ_Manual_Summary_Entity request2
//
//	) {
//		try {
//			System.out.println("Came to single controller");
//			// set date into all 3 entities
//
//			request2.setReport_date(asondate);
//
//			// call services
//			/* brrs_m_liq_reportservice.updateReport(request1); */
//			brrs_m_liq_reportservice.updateReport1(request2);
//
//			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
//		}
//	}

	@Autowired
	private BRRS_M_CA5_ReportService CA5reportService;

	@RequestMapping(value = "/CA5updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_CA5_ReportService.M_CA5_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_CA5_ReportService.M_CA5_Summary_Entity2 request2

	) {
		try {
			System.out.println("Came to single controller");
			// set date into all 4 entities
			request1.setReportDate(asondate);
			request2.setReportDate(asondate);

			// call services
			CA5reportService.updateReport1(request1);
			CA5reportService.updateReport2(request2);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_CA5_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate, // ✅ ISO format
			@RequestParam(required = false) String type,
			@ModelAttribute BRRS_M_CA5_ReportService.M_CA5_RESUB_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_CA5_ReportService.M_CA5_RESUB_Summary_Entity2 request2, HttpServletRequest req) {

		try {
			System.out.println("Came to M_CA5 Resub Controller");

			if (asondate != null) {
				request1.setReportDate(asondate);
				request2.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			}

			// Call service
			CA5reportService.updateResubReport(request1, request2);
			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_CA5 Resubmission Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateM_CA5_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSubAll(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_CA5_Summary_Entity1 request1, @ModelAttribute
	 * M_CA5_Summary_Entity2 request2, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to M_CA5 Resub Controller");
	 * 
	 * if (asondate != null) { request1.setReportDate(asondate);
	 * request2.setReportDate(asondate); System.out.println("🗓 Set Report Date: " +
	 * asondate); }
	 * 
	 * // ✅ Call service CA5reportService.updateReportReSub(request1, request2);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("M_FXR Resubmission Update Failed: " + e.getMessage()); } }
	 */
	@Autowired
	private BRRS_BDISB1_ReportService BDISB1reportService;

	@RequestMapping(value = "/BDISB1updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_BDISB1_ReportService.BDISB1_Summary_Entity request) {

		try {

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BDISB1reportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateBDISB1_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute BRRS_BDISB1_ReportService.BDISB1_RESUB_Summary_Entity request1,

			HttpServletRequest req) {

		try {

			System.out.println("Came to BDISB1 Resub Controller");

			if (asondate != null) {
				request1.setREPORT_DATE(asondate);
			}

			BDISB1reportService.updateResubReport(request1);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("BDISB1 Resubmission Update Failed : " + e.getMessage());
		}
	}

	/*
	 * @Autowired BRRS_M_INT_RATES_FCA_ReportService INT_RATES_FCAreportService;
	 * 
	 * @PostMapping("/INTRATESFCAupdateAll")
	 * 
	 * @ResponseBody public ResponseEntity<String> updateINTRATESFCAAllReports(
	 * 
	 * @RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
	 * 
	 * @RequestParam Map<String, String> allParams) { try {
	 * System.out.println("Came to INT_RATES_FCA controller");
	 * 
	 * INT_RATES_FCAreportService.updateDetailFromForm(asondate, allParams);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return ResponseEntity
	 * .status(HttpStatus.INTERNAL_SERVER_ERROR) .body("Update Failed: " +
	 * e.getMessage()); } }
	 */

	/*
	 * @RequestMapping(value = "/UpdateM_INT_RATES_FCA_ReSub", method = {
	 * RequestMethod.GET, RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_INT_RATES_FCA_Summary_Entity request, HttpServletRequest
	 * req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReportDate(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReportDate()); }
	 * 
	 * // Call service to create a new versioned row
	 * INT_RATES_FCAreportService.updateReportReSub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	@RequestMapping(value = "/UpdateM_INTRATESReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_INT_RATES_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			INTRATESreportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_INT_RATES_FCA_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_INT_RATES_FCA_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			INTRATESFCAreportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @Autowired BRRS_M_INT_RATES_ReportService INT_RATES_reportService;
	 * 
	 * @PostMapping("/INTRATESupdateAll")
	 * 
	 * @ResponseBody public ResponseEntity<String> updateINTRATESReports(
	 * 
	 * @RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
	 * 
	 * @RequestParam Map<String, String> allParams) { try {
	 * System.out.println("Came to INT_RATES controller");
	 * 
	 * INT_RATES_reportService.updateDetailFromForm(asondate, allParams);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return ResponseEntity
	 * .status(HttpStatus.INTERNAL_SERVER_ERROR) .body("Update Failed: " +
	 * e.getMessage()); } }
	 */

	/*
	 * @RequestMapping(value = "/UpdateM_INT_RATES_FCA_NEWReSub", method = {
	 * RequestMethod.GET, RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_INT_RATES_FCA_NEW_Summary_Entity request,
	 * HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReportDate(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReportDate()); }
	 * 
	 * // Call service to create a new versioned row
	 * INT_RATES_FCA_NEWreportService.updateReportReSub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	/*
	 * @PostMapping("/MOPTRupdateAll")
	 * 
	 * @ResponseBody public ResponseEntity<String> updateMOPTRAllReports(
	 * 
	 * @RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
	 * 
	 * @RequestParam Map<String, String> allParams) { try {
	 * System.out.println("Came to M_OPTR controller");
	 * 
	 * M_OPTRreportService.updateDetailFromForm(asondate, allParams);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return ResponseEntity
	 * .status(HttpStatus.INTERNAL_SERVER_ERROR) .body("Update Failed: " +
	 * e.getMessage()); } }
	 */

	@Autowired
	private BRRS_M_OPTR_ReportService BRRS_M_OPTR_reportservice;

	@RequestMapping(value = "/M_OPTRupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_OPTR_ReportService.M_OPTR_Summary_Entity request) {

		try {

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BRRS_M_OPTR_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_OPTR_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute BRRS_M_OPTR_ReportService.M_OPTR_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to M_OPTR Resub Controller");

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BRRS_M_OPTR_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_OPTR Resubmission Update Failed : " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_BDISB3_ReportService BDISB3reportService;

	@RequestMapping(value = "/BDISB3updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_BDISB3_ReportService.BDISB3_Summary_Entity request) {

		try {

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BDISB3reportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateBDISB3_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute BRRS_BDISB3_ReportService.BDISB3_RESUB_Summary_Entity request1,

			HttpServletRequest req) {

		try {

			System.out.println("Came to BDISB3 Resub Controller");

			if (asondate != null) {
				request1.setREPORT_DATE(asondate);
			}

			BDISB3reportService.updateResubReport(request1);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("BDISB3 Resubmission Update Failed : " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_MDISB5_ReportService MDISB5reportService;

	@RequestMapping(value = "/MDISB5updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_MDISB5_ReportService.MDISB5_Summary_Entity1 request1,
			@ModelAttribute BRRS_MDISB5_ReportService.MDISB5_Summary_Entity2 request2,
			@ModelAttribute BRRS_MDISB5_ReportService.MDISB5_Summary_Entity3 request3,
			HttpServletRequest req) {
		try {
			logger.info("Came to MDISB5updateAll controller");

			// ✅ 1. Fallback date extraction if Spring @DateTimeFormat received duplicate or unparsed date
			if (asondate == null && req != null) {
				String rawDate = req.getParameter("asondate");
				if (rawDate == null || rawDate.trim().isEmpty()) {
					rawDate = req.getParameter("todate");
				}
				if (rawDate != null && !rawDate.trim().isEmpty()) {
					// Handle duplicate comma-separated values like "30/09/2026,30/09/2026"
					if (rawDate.contains(",")) {
						rawDate = rawDate.split(",")[0].trim();
					}
					String[] formats = { "dd/MM/yyyy", "dd-MMM-yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "yyyy/MM/dd" };
					for (String fmt : formats) {
						try {
							asondate = new SimpleDateFormat(fmt, Locale.ENGLISH).parse(rawDate.trim());
							break;
						} catch (Exception ignored) {
						}
					}
				}
			}

			// ✅ 2. Validate that asondate is available
			if (asondate == null) {
				logger.warn("MDISB5updateAll: asondate is null or could not be parsed");
				return ResponseEntity.status(HttpStatus.BAD_REQUEST)
						.body("Update Failed: Report Date (asondate) is required.");
			}

			logger.info("MDISB5updateAll: Using report date: {}", asondate);

			// ✅ 3. Explicitly set REPORT_DATE into all 3 entity parts
			request1.setREPORT_DATE(asondate);
			request2.setREPORT_DATE(asondate);
			request3.setREPORT_DATE(asondate);

			// ✅ 4. Execute updates into MOD tables for Part 1, Part 2, and Part 3
			MDISB5reportService.updateReport(request1);
			MDISB5reportService.updateReport2(request2);
			MDISB5reportService.updateReport3(request3);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			logger.error("Error in MDISB5updateAll", e);

			// Extract the deepest root cause (e.g., Oracle ORA- error or missing record)
			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Update Failed : " + root.getMessage());
		}
	}
	@RequestMapping(value = "/UpdateMDISB5_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute BRRS_MDISB5_ReportService.MDISB5_RESUB_Summary_Entity1 request1,
			@ModelAttribute BRRS_MDISB5_ReportService.MDISB5_RESUB_Summary_Entity2 request2,
			@ModelAttribute BRRS_MDISB5_ReportService.MDISB5_RESUB_Summary_Entity3 request3,

			HttpServletRequest req) {

		try {

			System.out.println("Came to MDISB5 Resub Controller");

			if (asondate != null) {
				request1.setREPORT_DATE(asondate);
				request2.setREPORT_DATE(asondate);
				request3.setREPORT_DATE(asondate);
			}

			MDISB5reportService.updateResubReport(request1, request2, request3);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("MDISB5 Resubmission Update Failed : " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateMDISB5_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute MDISB5_Summary_Entity1 entity1, @ModelAttribute
	 * MDISB5_Summary_Entity2 entity2,
	 * 
	 * @ModelAttribute MDISB5_Summary_Entity3 entity3,
	 * 
	 * HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to MDISB5 Resub Controller");
	 * 
	 * if (asondate != null) {
	 * 
	 * entity1.setReportDate(asondate); entity2.setReportDate(asondate);
	 * entity3.setReportDate(asondate);
	 * 
	 * System.out.println("Set Report Date: " + asondate);
	 * 
	 * } else { System.out.println("Using entity dates: " +
	 * entity1.getReportDate()); }
	 * 
	 * // Call service → creates versioned archival copies
	 * BRRS_MDISB5_ReportService.updateReportReSub(entity1, entity2, entity3);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	/*
	 * 
	 * 
	 * @RequestMapping(value = "/updateMDISB5All", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateAllReports(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute MDISB5_Summary_Entity1 request1, @ModelAttribute
	 * MDISB5_Summary_Entity2 request2,
	 * 
	 * @ModelAttribute MDISB5_Summary_Entity3 request3
	 * 
	 * ) { try { System.out.println("Came to single controller"); // set date into
	 * all 4 entities request1.setReportDate(asondate);
	 * request2.setReportDate(asondate); request3.setReportDate(asondate);
	 * 
	 * 
	 * 
	 * // call services brrs_MDISB5_ReportService.updateReport1(request1);
	 * brrs_MDISB5_ReportService.updateReport2(request2);
	 * brrs_MDISB5_ReportService.updateReport3(request3);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed: " + e.getMessage()); } }
	 * 
	 * @RequestMapping(value = "/UpdateMDISB5_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSubAll(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute MDISB5_Summary_Entity1 request1, @ModelAttribute
	 * MDISB5_Summary_Entity2 request2,
	 * 
	 * @ModelAttribute MDISB5_Summary_Entity3 request3, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to MDISB5 Resub Controller");
	 * 
	 * if (asondate != null) { request1.setReportDate(asondate);
	 * System.out.println("🗓 Set Report Date: " + asondate); }
	 * 
	 * // ✅ Call service
	 * 
	 * brrs_MDISB5_ReportService.updateReportReSub(request1, request2, request3);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("MDISB5 Resubmission Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	private BRRS_M_CR_ReportService BRRS_M_CR_ReportService;

	@RequestMapping(value = "/updateCRAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllCRReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_CR_ReportService.M_CR_Summary_Entity request1) {
		try {
			System.out.println("Came to single controller");
			// set date into all 4 entities
			request1.setReport_date(asondate);
			// call services
			BRRS_M_CR_ReportService.updateReport(request1);
			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_SECL_ReportService SECLreportService;

	@Autowired
	private UserProfileRep userProfileRep;

	@Autowired
	private AuditService auditService;

	private static boolean isMaker(String role) {
		if (role == null)
			return false;
		String r = role.trim().toUpperCase();
		return r.equals("MAKER") || r.equals("M") || r.equals("MAN") || r.equals("MANAGER") || r.equals("B")
				|| r.equals("ADMIN") || r.equals("A");
	}

	private static boolean isChecker(String role) {
		if (role == null)
			return false;
		String r = role.trim().toUpperCase();
		return r.equals("CHECKER") || r.equals("C") || r.equals("MAN") || r.equals("MANAGER") || r.equals("B")
				|| r.equals("ADMIN") || r.equals("A");
	}

	// =========================================================
	// MAKER — writes edits into BRRS_M_SECL_MOD_SUMMARYTABLE only.
	// =========================================================
	@RequestMapping(value = "/SECLupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_SECL_Summary_Entity request1, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ MAN allowed — a Manager acts as both Maker and Checker
			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit SECL modifications. Current role: " + role);
			}

			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("Came to SECLupdateAll (MAKER) for date: " + asondate);
			request1.setReportDate(asondate);

			// Writes only to BRRS_M_SECL_MOD_SUMMARYTABLE
			SECLreportService.updateReport(request1);

			return ResponseEntity.ok("Modified successfully — pending Checker approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// CHECKER (by date) — MOD → LIVE Summary + Detail
	// =========================================================
	@RequestMapping(value = "/approveSECL", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveSECL(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ MAN allowed — a Manager can approve
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can approve SECL modifications. Current role: " + role);
			}

			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("Came to approveSECL (CHECKER) for date: " + asondate);

			// Reads BRRS_M_SECL_MOD_SUMMARYTABLE where MODIFY_FLG='Y',
			// copies to LIVE Summary + Detail, sets MODIFY_FLG='N'
			SECLreportService.approveReport(asondate);

			return ResponseEntity.ok("Approved successfully — MOD values transferred to live tables.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approval Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// CHECKER (by audit id) — from audit screen "Verify" button
	// =========================================================
	@RequestMapping(value = "/verifyAuditSECL", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditSECL(@RequestParam("auditId") Long auditId, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ MAN allowed — a Manager can verify
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify. Current role: " + role);
			}

			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// RESUB — unchanged
	// =========================================================
	@RequestMapping(value = "/UpdateM_SECL_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_SECL_Resub_Summary_Entity request, HttpServletRequest req) {
		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			SECLreportService.updateReportReSub(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_OR2_ReportService OR2reportService;

	@RequestMapping(value = "/OR2updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_OR2_ReportService.M_OR2_Summary_Entity request1, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_OR2 modifications. Current role: " + role);
			}
			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}
			System.out.println("Came to M_OR2 MAKER update for date: " + asondate);
			request1.setReport_date(asondate);
			OR2reportService.updateReport(request1); // MOD-only
			return ResponseEntity.ok("Modified successfully — pending Checker approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// ─────────────────────────────────────────────────────────────
	// M_OR2 — CHECKER approve by date
	// ─────────────────────────────────────────────────────────────
	@RequestMapping(value = "/approveOR2", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveOR2(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can approve M_OR2. Current role: " + role);
			}
			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}
			System.out.println("Came to M_OR2 CHECKER approve for date: " + asondate);
			OR2reportService.approveReport(asondate);
			return ResponseEntity.ok("Approved successfully — MOD values transferred to live tables.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approval Failed: " + e.getMessage());
		}
	}

	// ─────────────────────────────────────────────────────────────
	// M_OR2 — CHECKER verify by auditId (routes through AuditService)
	// ─────────────────────────────────────────────────────────────
	@RequestMapping(value = "/verifyAuditOR2", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditOR2(@RequestParam("auditId") Long auditId, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_OR2. Current role: " + role);
			}
			auditService.verifyAndTransferReport(auditId);
			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_OR2_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_OR2_ReportService.M_OR2_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			OR2reportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

//	@RequestMapping(value = "/UpdateM_OR2_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateReportReSub(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//			@ModelAttribute M_OR2_Summary_Entity request,
//			HttpServletRequest req) {
//
//		try {
//			System.out.println("Came to Resub Controller");
//
//			if (asondate != null) {
//				// Set the asondate into the entity
//				request.setReportDate(asondate);
//				System.out.println("Set Report Date: " + asondate);
//			} else {
//				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
//			}
//
//			// Call service to create a new versioned row
//			OR2reportService.updateReportReSub(request);
//
//			return ResponseEntity.ok("Resubmission Updated Successfully");
//
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//					.body("Resubmission Update Failed: " + e.getMessage());
//		}
//	}

	@Autowired
	private BRRS_M_INT_RATES_ReportService INTRATESreportService;

	@RequestMapping(value = "/INTRATESupdateAll", method = { RequestMethod.GET, RequestMethod.POST })

	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_INT_RATES_Summary_Entity request1

	) {
		try {
			System.out.println("Came to single controller"); // set date into all 4 entities
			request1.setReportDate(asondate);

			// call services
			INTRATESreportService.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_INT_RATES_NEW_ReportService brrs_m_int_new_rates_reportservice;

	@RequestMapping(value = "/INTRATESNEWupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_INT_RATES_NEW_Summary_Entity request1

	) {
		try {
			System.out.println("Came to single controller");
			// set date into all 4 entities
			request1.setReport_date(asondate);

			// call services
			brrs_m_int_new_rates_reportservice.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateM_INTRATESReSub", method = {
	 * RequestMethod.GET, RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_INT_RATES_Summary_Entity request, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReportDate(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReportDate()); }
	 * 
	 * // Call service to create a new versioned row
	 * INTRATESreportService.updateReportReSub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	BRRS_M_CA7_ReportService M_CA7_ReportService;

	@RequestMapping(value = "/MCA7updateAll", method = RequestMethod.POST)
	@ResponseBody
	public ResponseEntity<String> updateAllReports(@RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam String type, @ModelAttribute BRRS_M_CA7_ReportService.M_CA7_Summary_Entity summary,
			@ModelAttribute BRRS_M_CA7_ReportService.M_CA7_Detail_Entity detail) {

		try {
			System.out.println("Came to single controller");
			System.out.println("Type = " + type);

			// set report date in both entities
			summary.setReportDate(asondate);
			detail.setReportDate(asondate);

			if ("ARCHIVAL".equalsIgnoreCase(type)) {

				BRRS_M_CA7_ReportService.M_CA7_Archival_Summary_Entity archival = new BRRS_M_CA7_ReportService.M_CA7_Archival_Summary_Entity();
				BeanUtils.copyProperties(summary, archival);
				// call archival service if needed

			} else {
				// UPDATE BOTH TABLES
				M_CA7_ReportService.updateReport(summary);
				M_CA7_ReportService.updateDetail(detail);
			}

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_SFINP1_ReportService M_SFINP1_ReportService;

	@RequestMapping(value = "/MSFINP1updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(@RequestParam(value = "asondate", required = false) String asondateStr,
			@RequestParam(value = "todate", required = false) String todateStr,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute M_SFINP1_Summary_Manual_Entity request1, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_SFINP1 modifications. Current role: " + role);
			}

			System.out.println("Came to MSFINP1updateAll (MAKER): type=" + type + ", version=" + version + ", entry="
					+ entry + ", asondate=" + asondateStr + ", role=" + role);

			Date parsedDate = null;
			String dateStr = (asondateStr != null && !asondateStr.trim().isEmpty()) ? asondateStr : todateStr;
			if (dateStr == null || dateStr.trim().isEmpty()) {
				dateStr = req.getParameter("asondate");
			}
			if (dateStr != null && !dateStr.trim().isEmpty()) {
				String[] patterns = { "dd/MM/yyyy", "dd-MMM-yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(dateStr.trim());
						break;
					} catch (Exception ignored) {
					}
				}
			}

			if (parsedDate == null) {
				return ResponseEntity.badRequest().body("Invalid or missing asondate: " + dateStr);
			}

			request1.setREPORT_DATE(parsedDate);

			if (version != null && !version.isEmpty()) {
				try {
					request1.setREPORT_VERSION(new BigDecimal(version));
				} catch (Exception ex) {

				}
			}

			ResponseEntity<?> response = M_SFINP1_ReportService.updateReport(request1, type, version, entry);

			return ResponseEntity.status(response.getStatusCode()).body(String.valueOf(response.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/verifyAuditSFINP1", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditSFINP1(@RequestParam("auditId") Long auditId, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_SFINP1. Current role: " + role);
			}

			System.out.println("Came to verifyAuditSFINP1 (CHECKER) for auditId=" + auditId + ", role=" + role);

			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/approveSFINP1", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveSFINP1(@RequestParam(value = "asondate", required = false) String asondateStr,
			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can approve M_SFINP1. Current role: " + role);
			}

			Date parsedDate = null;
			if (asondateStr != null && !asondateStr.trim().isEmpty()) {
				String[] patterns = { "dd/MM/yyyy", "dd-MMM-yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(asondateStr.trim());
						break;
					} catch (Exception ignored) {
					}
				}
			}
			if (parsedDate == null) {
				return ResponseEntity.badRequest().body("Invalid or missing asondate: " + asondateStr);
			}

			System.out.println("Came to approveSFINP1 (CHECKER) for date: " + parsedDate + ", role=" + role);

			M_SFINP1_ReportService.approveReport(parsedDate);

			return ResponseEntity.ok("Approved successfully — MOD values transferred to live tables.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approval Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_SLS_INPUT_SHT_ReportService BRRS_SLS_INPUT_SHT_reportservice;

	@RequestMapping(value = { "/SLSupdateAll", "/SLS_REPORTupdateAll" }, method = { RequestMethod.GET,
			RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllSLSReports(
			@RequestParam(value = "asondate", required = false) String asondateStr,
			@RequestParam(value = "todate", required = false) String todateStr,
			@ModelAttribute SLS_INPUT_SHT_Summary_Entity request1, HttpServletRequest req) {
		try {
			System.out.println("Came to SLS updateAll controller: asondate=" + asondateStr + ", todate=" + todateStr);

			Date parsedDate = null;
			String dateStr = (asondateStr != null && !asondateStr.trim().isEmpty()) ? asondateStr : todateStr;
			if (dateStr == null || dateStr.trim().isEmpty()) {
				dateStr = req.getParameter("asondate");
			}
			if (dateStr != null && !dateStr.trim().isEmpty()) {
				String[] patterns = { "dd/MM/yyyy", "dd-MMM-yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(dateStr.trim());
						break;
					} catch (ParseException ignored) {
					}
				}
			}

			if (parsedDate != null) {
				request1.setREPORT_DATE(parsedDate);
			}

			BRRS_SLS_INPUT_SHT_reportservice.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// Resub "Modify" — pulls one archived (date, version) snapshot into the live
	// tables,
	// replacing whatever is currently live for that date.
	@PostMapping("/M_SFINP1PromoteResubToLive")
	@ResponseBody
	public ResponseEntity<String> promoteM_SFINP1ResubToLive(
			@RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date reportDate, @RequestParam BigDecimal version) {
		try {
			M_SFINP1_ReportService.promoteResubToLive(reportDate, version);
			return ResponseEntity.ok("Promoted to live.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Promote Failed: " + e.getMessage());
		}
	}

	// Resub "Finalise" — reruns BRRS_M_SFINP1_SUMMARY_PROCEDURE for the report's
	// date, then
	// archives the resulting live state as a new, incremented REPORT_VERSION.
	@PostMapping("/M_SFINP1FinaliseResub")
	@ResponseBody
	public ResponseEntity<String> finaliseM_SFINP1Resub(
			@RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date reportDate) {
		try {
			M_SFINP1_ReportService.finaliseResub(reportDate);
			return ResponseEntity.ok("Finalised.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Finalise Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_SEC_ReportService SECreportService;

	@RequestMapping(value = "/SECupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_SEC_ReportService.BRRS_M_SEC_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_SEC_ReportService.BRRS_M_SEC_Summary_Entity2 request2,
			@ModelAttribute BRRS_M_SEC_ReportService.BRRS_M_SEC_Summary_Entity3 request3,
			@ModelAttribute BRRS_M_SEC_ReportService.BRRS_M_SEC_Summary_Entity4 request4) {

		try {
			System.out.println("Came to single controller");

			if (asondate != null) {
				request1.setReport_date(asondate);
				request2.setReport_date(asondate);
				request3.setReport_date(asondate);
				request4.setReport_date(asondate);
			}

			SECreportService.updateReport(request1, request2, request3, request4);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_SEC_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(required = false) String type,
			@RequestParam(required = false) BigDecimal version,
			@ModelAttribute BRRS_M_SEC_ReportService.M_SEC_RESUB_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_SEC_ReportService.M_SEC_RESUB_Summary_Entity2 request2,
			@ModelAttribute BRRS_M_SEC_ReportService.M_SEC_RESUB_Summary_Entity3 request3,
			@ModelAttribute BRRS_M_SEC_ReportService.M_SEC_RESUB_Summary_Entity4 request4, HttpServletRequest req) {

		try {
			System.out.println("Came to M_SEC Resub Controller");

			if (asondate != null) {
				request1.setReport_date(asondate);
				request2.setReport_date(asondate);
				request3.setReport_date(asondate);
				request4.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);
			}

			Date reportDate = (asondate != null) ? asondate : request1.getReport_date();
			if (version != null && reportDate != null) {
				BigDecimal maxVersion = SECreportService.findMaxVersion17(reportDate);
				if (maxVersion != null && version.compareTo(maxVersion) < 0) {
					return ResponseEntity.status(HttpStatus.BAD_REQUEST)
							.body("Only the highest version (" + maxVersion.toPlainString() + ") of this report date can be modified.");
				}
			}

			// Call service
			BigDecimal newVersion = SECreportService.updateResubReport(request1, request2, request3, request4);
			return ResponseEntity.ok()
					.header("X-New-Version", newVersion != null ? newVersion.toPlainString() : "")
					.body("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_SEC Resubmission Update Failed: " + e.getMessage());
		}
	}

//	@RequestMapping(value = "/UpdateM_SEC_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateReportReSub(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//			@ModelAttribute BRRS_M_SEC_Summary_Entity1 request1,
//			@ModelAttribute BRRS_M_SEC_Summary_Entity2 request2,
//			@ModelAttribute BRRS_M_SEC_Summary_Entity3 request3,
//			@ModelAttribute BRRS_M_SEC_Summary_Entity4 request4,
//			HttpServletRequest req) {
//
//		try {
//			System.out.println("Came to Resub Controller");
//
//			if (asondate != null) {
//				// Set the asondate into the entity
//				request1.setReportDate(asondate);
//				request2.setReportDate(asondate);
//				request3.setReportDate(asondate);
//				request4.setReportDate(asondate);
//				System.out.println("Set Report Date: " + asondate);
//			} else {
//				System.out.println("Asondate parameter is null; using entity value: " + request1.getReportDate());
//				System.out.println("Asondate parameter is null; using entity value: " + request2.getReportDate());
//				System.out.println("Asondate parameter is null; using entity value: " + request3.getReportDate());
//				System.out.println("Asondate parameter is null; using entity value: " + request4.getReportDate());
//			}
//
//			// Call service to create a new versioned row
//			SECreportService.updateReport(request1);
//			SECreportService.updateReport2(request2);
//			SECreportService.updateReport3(request3);
//			SECreportService.updateReport4(request4);
//
//			return ResponseEntity.ok("Resubmission Updated Successfully");
//
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//					.body("Resubmission Update Failed: " + e.getMessage());
//		}
//	}

	@Autowired
	private BRRS_M_INT_RATES_FCA_ReportService INTRATESFCAreportService;

	@RequestMapping(value = "/INTRATESFCAupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_INT_RATES_FCA_Summary_Entity request1) {

		try {
			System.out.println("Came to single controller");

			if (asondate != null) {
				request1.setReportDate(asondate);
				request1.setReport_date(asondate);
			}

			// call services
			INTRATESFCAreportService.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @Autowired private BRRS_M_INT_RATES_FCA_NEW_ReportService
	 * INTRATESFCACreportService;
	 */
	/*
	 * @RequestMapping(value = "/INTRATESFCACupdateAll", method = {
	 * RequestMethod.GET, RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateAllReports(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_INT_RATES_FCA_NEW_Summary_Entity request1
	 * 
	 * ) { try { System.out.println("Came to single controller"); // set date into
	 * all 4 entities request1.setReportDate(asondate);
	 * 
	 * // call services INTRATESFCACreportService.updateReport(request1);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	BRRS_M_SRWA_12F_ReportService M_SRWA_12FreportService;

	// =========================================================
	// M_SRWA_12F — MAKER (writes into BRRS_M_SRWA_12F_MOD_SUMMARYTABLE only)
	// =========================================================
	@RequestMapping(value = "/SRWA12FupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(@RequestParam(value = "asondate", required = false) String asondateStr,
			@ModelAttribute BRRS_M_SRWA_12F_ReportService.M_SRWA_12F_Summary_Entity request, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ MAKER gate — MAN/ADMIN allowed as dual-role
			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_SRWA_12F modifications. Current role: " + role);
			}

			System.out
					.println("came to SRWA12FupdateAll (MAKER) controller, asondate=" + asondateStr + ", role=" + role);

			Date parsedDate = null;
			if (asondateStr != null && !asondateStr.trim().isEmpty()) {
				String[] patterns = { "dd-MMM-yyyy", "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(asondateStr.trim());
						break;
					} catch (ParseException ignored) {
					}
				}
			}

			if (parsedDate == null) {
				return ResponseEntity.badRequest().body("Invalid or missing asondate: " + asondateStr);
			}

			request.setReport_date(parsedDate);

			// ⚠️ Writes ONLY to BRRS_M_SRWA_12F_MOD_SUMMARYTABLE. Live tables untouched.
			M_SRWA_12FreportService.updateReport(request);

			return ResponseEntity.ok("Modification saved. Pending Checker verification.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// M_SRWA_12F — CHECKER (by date) → MOD → LIVE Summary + Detail
	// =========================================================
	@RequestMapping(value = "/approveSRWA12F", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveSRWA12F(@RequestParam(value = "asondate", required = false) String asondateStr,
			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ CHECKER gate — MAN/ADMIN allowed
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
						"Only Checker (or MAN/ADMIN) can approve M_SRWA_12F modifications. Current role: " + role);
			}

			Date parsedDate = null;
			if (asondateStr != null && !asondateStr.trim().isEmpty()) {
				String[] patterns = { "dd-MMM-yyyy", "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(asondateStr.trim());
						break;
					} catch (ParseException ignored) {
					}
				}
			}
			if (parsedDate == null) {
				return ResponseEntity.badRequest().body("Invalid or missing asondate: " + asondateStr);
			}

			System.out.println("came to approveSRWA12F (CHECKER) for date: " + parsedDate + ", role=" + role);

			// ⚠️ Service method must exist: copies MOD → LIVE summary + detail, flips
			// MODIFY_FLG='N'
			M_SRWA_12FreportService.approveReport(parsedDate);

			return ResponseEntity.ok("Approved successfully — MOD values transferred to live tables.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approval Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// M_SRWA_12F — CHECKER (by auditId) → routes through AuditService
	// =========================================================
	@RequestMapping(value = "/verifyAuditSRWA12F", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditSRWA12F(@RequestParam("auditId") Long auditId, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ CHECKER gate — MAN/ADMIN allowed
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_SRWA_12F. Current role: " + role);
			}

			System.out.println("came to verifyAuditSRWA12F (CHECKER) for auditId: " + auditId + ", role=" + role);

			// ⚠️ This path dispatches to AuditService.transferMSRWA12FData(auditRecord)
			// — see AuditService §1.1 in the previous review for the required branch.
			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_SRWA_12F_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(value = "asondate", required = false) String asondateStr,
			@ModelAttribute BRRS_M_SRWA_12F_ReportService.M_SRWA_12F_Resub_Summary_Entity request,
			HttpServletRequest req) {

		try {
			System.out.println("Came to SRWA12F Resub Controller, asondate=" + asondateStr);

			Date parsedDate = null;
			if (asondateStr != null && !asondateStr.trim().isEmpty()) {
				String[] patterns = { "dd-MMM-yyyy", "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(asondateStr.trim());
						break;
					} catch (ParseException ignored) {
					}
				}
			}

			if (parsedDate == null) {
				return ResponseEntity.badRequest().body("Invalid or missing asondate: " + asondateStr);
			}

			request.setReport_date(parsedDate);

			M_SRWA_12FreportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_EPR_ReportService brrs_m_epr_reportservice;

	@RequestMapping(value = "/M_EPRupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_EPR_ReportService.M_EPR_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);

			// call services
			brrs_m_epr_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_EPR_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_EPR_ReportService.M_EPR_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			brrs_m_epr_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_LA2_ReportService BRRS_M_LA2_reportservice;

	@RequestMapping(value = "/M_LA2updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_LA2_ReportService.M_LA2_Summary_Entity request) {

		try {

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BRRS_M_LA2_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully.Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_LA2_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute BRRS_M_LA2_ReportService.M_LA2_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to M_LA2 Resub Controller");

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BRRS_M_LA2_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_LA2 Resubmission Update Failed : " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_OB_ReportService BRRS_M_OB_reportservice;

	@RequestMapping(value = "/M_OBupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_OB_ReportService.M_OB_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			if (asondate != null) {
				request.setReportDate(asondate);
			}

			// call services
			BRRS_M_OB_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_OB_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_OB_ReportService.M_OB_Resub_Summary_Entity request, HttpServletRequest req) {

		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				// Set the asondate into the entity
				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			// Call service to create a new versioned row
			BRRS_M_OB_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}
	/*
	 * @Autowired private BRRS_M_CA3_ReportService BRRS_M_CA3_reportservice;
	 * 
	 * @RequestMapping(value = "/M_CA3update", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReport(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_CA3_Summary_Entity request) {
	 * 
	 * try { System.out.println("came to single controller");
	 * 
	 * // ✅ set the asondate into entity request.setREPORT_DATE(asondate);
	 * 
	 * // call services BRRS_M_CA3_reportservice.updateReport(request);
	 * BRRS_M_CA3_reportservice.updateReport2(request);
	 * BRRS_M_CA3_reportservice.updateReport3(request);
	 * BRRS_M_CA3_reportservice.updateReport4(request);
	 * BRRS_M_CA3_reportservice.updateReport5(request);
	 * BRRS_M_CA3_reportservice.updateReport6(request);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	private BRRS_M_CA3_ReportService BRRS_M_CA3_reportservice;

	@RequestMapping(value = "/M_CA3update", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_CA3_Summary_Entity request) {

		try {
			System.out.println("Came to M_CA3 single controller");

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BRRS_M_CA3_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_CA3_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_CA3_Resub_Summary_Entity request, HttpServletRequest req) {

		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				// Set the asondate into the entity
				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			// Call service to create a new versioned row
			BRRS_M_CA3_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_CR_ReportService BRRS_M_CR_reportservice;

	@RequestMapping(value = "/M_CRupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_CR_ReportService.M_CR_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);

			// call services

			BRRS_M_CR_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_CR_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_CR_ReportService.M_CR_Resub_Summary_Entity request, HttpServletRequest req) {

		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				// Set the asondate into the entity
				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			// Call service to create a new versioned row
			BRRS_M_CR_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateM_EPR_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportResub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_EPR_Summary_Entity request, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReport_date(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReport_date()); }
	 * 
	 * // Call service to create a new versioned row
	 * brrs_m_epr_reportservice.updateReportResub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	BRRS_M_SRWA_12A_ReportService brrs_m_srwa_12a_reportservice;

	@PostMapping("/M_SRWA_12AupdateAll")
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam Map<String, String> allParams,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_Entity2 request2,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_Entity3 request3,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_Entity4 request4,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_Entity5 request5,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_Entity6 request6,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_Entity7 request7,
			@ModelAttribute BRRS_M_SRWA_12A_ReportService.M_SRWA_12A_Summary_M_Entity request8) {

		if (asondate == null) {
			return ResponseEntity.badRequest().body("Update Failed: report date (asondate) was not received.");
		}
		try {
			Set<String> sent = new HashSet<>();
			for (String k : allParams.keySet()) {
				if (!"asondate".equalsIgnoreCase(k))
					sent.add(k.toLowerCase());
			}
			brrs_m_srwa_12a_reportservice.updateAllReports(asondate, sent, request1, request2, request3, request4,
					request5, request6, request7, request8);
			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			logger.error("M_SRWA_12A update failed", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

//	@Autowired
//	BRRS_M_SRWA_12A_New_ReportService brrs_M_SRWA_12A_New_reportservice;
//
//	@RequestMapping(value = "/M_SRWA_12ANEWupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateAllReports(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//
//			@ModelAttribute M_SRWA_12A_New_Summary_Entity1 request1,
//			@ModelAttribute M_SRWA_12A_NEW_Summary_Entity2 request2,
//			@ModelAttribute M_SRWA_12A_NEW_Summary_Entity3 request3,
//			@ModelAttribute M_SRWA_12A_NEW_Summary_Entity4 request4,
//			@ModelAttribute M_SRWA_12A_NEW_Summary_Entity5 request5,
//			@ModelAttribute M_SRWA_12A_NEW_Summary_Entity6 request6,
//			@ModelAttribute M_SRWA_12A_NEW_Summary_Entity7 request7,
//			@ModelAttribute M_SRWA_12A_NEW_Summary_Entity8 request8) {
//		try {
//			System.out.println("Came to single controller");
//
//			// set date into all 3 entities
//			request1.setReport_date(asondate);
//			request2.setReport_date(asondate);
//			request3.setReport_date(asondate);
//			request4.setReport_date(asondate);
//			request5.setReport_date(asondate);
//			request6.setReport_date(asondate);
//			request7.setReport_date(asondate);
//			request8.setReport_date(asondate);
//
//			// call services
//			brrs_M_SRWA_12A_New_reportservice.updateReport1(request1);
//			brrs_M_SRWA_12A_New_reportservice.updateReport2(request2);
//			brrs_M_SRWA_12A_New_reportservice.updateReport3(request3);
//			brrs_M_SRWA_12A_New_reportservice.updateReport4(request4);
//			brrs_M_SRWA_12A_New_reportservice.updateReport5(request5);
//			brrs_M_SRWA_12A_New_reportservice.updateReport6(request6);
//			brrs_M_SRWA_12A_New_reportservice.updateReport7(request7);
//			brrs_M_SRWA_12A_New_reportservice.updateReport8(request8);
//
//			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
//		}
//	}

	@RequestMapping(value = "/{reportid}/Detailspage", method = { RequestMethod.GET, RequestMethod.POST })
	public ModelAndView reportDetail(@PathVariable("reportid") String reportid,
			@RequestParam(value = "asondate", required = false) String asondate, HttpServletRequest request) {

		logger.info("Report Details request: reportId={}, asondate={}", reportid, asondate);
		return regulatoryReportServices.getReportDetails(reportid, request);
	}

	@RequestMapping(value = "/{reportid}/update", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<?> updateDetail(@PathVariable("reportid") String reportid, HttpServletRequest request) {
		return regulatoryReportServices.updateReportDetails(reportid, request);
	}

	@RequestMapping(value = "/{reportid}/regenprocedure", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<?> regenprocedure(@PathVariable("reportid") String reportid, HttpServletRequest request) {
		return regulatoryReportServices.regenprocedure(reportid, request);
	}

	@Autowired
	private BRRS_M_SRWA_12B_ReportService brrs_m_srwa_12b_reportservice;

	@RequestMapping(value = "/MSRWA12BupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_SRWA_12B_Summary_Entity1 request1, @ModelAttribute M_SRWA_12B_Summary_Entity2 request2,
			@ModelAttribute M_SRWA_12B_Summary_Entity3 request3, @ModelAttribute M_SRWA_12B_Summary_Entity4 request4,
			@ModelAttribute M_SRWA_12B_Summary_Entity5 request5, @ModelAttribute M_SRWA_12B_Summary_Entity6 request6,
			@ModelAttribute M_SRWA_12B_Summary_Entity7 request7, @ModelAttribute M_SRWA_12B_Summary_Entity8 request8

	) {
		try {
			System.out.println("Came to single controller");

			if (asondate != null) {
				request1.setReportDate(asondate);
				request2.setReportDate(asondate);
				request3.setReportDate(asondate);
				request4.setReportDate(asondate);
				request5.setReportDate(asondate);
				request6.setReportDate(asondate);
				request7.setReportDate(asondate);
				request8.setReportDate(asondate);
			}

			// call service
			brrs_m_srwa_12b_reportservice.updateReport(request1, request2, request3, request4, request5, request6,
					request7, request8);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// @RequestMapping(value = "/updateMLA1", method = { RequestMethod.GET,
	// RequestMethod.POST })
	// @ResponseBody
	// public String updateMPLL(@ModelAttribute M_LA1_Detail_Entity Data) {
	// System.out.println("Came to Controller ");
	// System.out.println("Received update for ACCT_NO: " + Data.getAcct_number());
	// System.out.println("sanction value: " + Data.getSanction_limit());
	// System.out.println("balance value: " + Data.getAcct_balance_in_pula());
	//
	// boolean updated = brrs_M_LA1_ReportService.updateProvision(Data);
	//
	// if (updated) {
	// return "M_LA1 Detail updated successfully!";
	// } else {
	// return "Record not found for update!";
	// }
	// }
	//
	// @Autowired
	// private BRRS_M_LA1_Detail_Repo M_LA1_Detail_Repo;
	//
	// @RequestMapping(value = "/MLA1_Detail", method = { RequestMethod.GET,
	// RequestMethod.POST })
	// public String showMLA1Detail(@RequestParam(required = false) String formmode,
	// @RequestParam(required = false) String acctNo, @RequestParam(required =
	// false) BigDecimal sanction_limit,
	// @RequestParam(required = false) BigDecimal acct_balance_in_pula, Model model)
	// {
	//
	// M_LA1_Detail_Entity la1Entity = M_LA1_Detail_Repo.findByAcctnumber(acctNo);
	//
	// if (la1Entity != null) {
	//
	// if (sanction_limit != null) {
	// la1Entity.setSanction_limit(sanction_limit);
	// }
	// if (acct_balance_in_pula != null) {
	// la1Entity.setAcct_balance_in_pula(acct_balance_in_pula);
	// }
	//
	// if (sanction_limit != null || acct_balance_in_pula != null) {
	// M_LA1_Detail_Repo.save(la1Entity);
	// System.out.println("Updated Sanction Limit / Account Balance for ACCT_NO: " +
	// acctNo);
	// }
	//
	// Date reportDate = la1Entity.getReport_date();
	// SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy");
	// String formattedDate = formatter.format(reportDate);
	// model.addAttribute("asondate", formattedDate);
	// }
	//
	// model.addAttribute("displaymode", "edit");
	// model.addAttribute("formmode", "edit");
	// model.addAttribute("Data", la1Entity);
	//
	// return "BRRS/M_LA1";
	// }

	@Autowired
	private BRRS_Q_RLFA2_ReportService q_rlfa2_reportService;

	@RequestMapping(value = "/Q_RLFA2update", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_Q_RLFA2_ReportService.Q_RLFA2_Summary_Entity request) {
		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);

			// call services
			q_rlfa2_reportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateQ_RLFA2_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_Q_RLFA2_ReportService.Q_RLFA2_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			q_rlfa2_reportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateQ_RLFA2_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute Q_RLFA2_Summary_Entity request, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReport_date(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReport_date()); }
	 * 
	 * // Call service to create a new versioned row
	 * q_rlfa2_reportService.updateReportResub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

//	@Autowired
//	BRRS_Q_RLFA1_ReportService brrs_q_rlfa1_reportservice;
//
//	@RequestMapping(value = "/Q_RLFA1update", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateReport(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//			@ModelAttribute BRRS_Q_RLFA1_ReportService.Q_RLFA1_Summary_Entity request) {
//
//		try {
//			System.out.println("came to single controller");
//
//			// ✅ set the asondate into entity
//			request.setReport_date(asondate);
//
//			// call services
//			brrs_q_rlfa1_reportservice.updateReport(request);
//
//			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
//		}
//	}
//
//	@RequestMapping(value = "/UpdateQ_RLFA1_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateReportReSub(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//			@ModelAttribute BRRS_Q_RLFA1_ReportService.Q_RLFA1_Resub_Summary_Entity request, HttpServletRequest req) {
//
//		try {
//			System.out.println("Came to Resub Controller");
//
//			if (asondate != null) {
//				// Set the asondate into the entity
//				request.setReport_date(asondate);
//				System.out.println("Set Report Date: " + asondate);
//			} else {
//				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
//			}
//
//			// Call service to create a new versioned row
//			brrs_q_rlfa1_reportservice.updateResubReport(request);
//
//			return ResponseEntity.ok("Resubmission Updated Successfully");
//
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//					.body("Resubmission Update Failed: " + e.getMessage());
//		}
//	}

	@Autowired
	BRRS_M_RPD_ReportService BRRS_M_RPD_ReportService;

	@RequestMapping(value = "/M_RPDupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport1(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_RPD_Summary_Entity1 request1, @ModelAttribute M_RPD_Summary_Entity2 request2,
			@ModelAttribute M_RPD_Summary_Entity3 request3, @ModelAttribute M_RPD_Summary_Entity4 request4,
			@ModelAttribute M_RPD_Summary_Entity5 request5, @ModelAttribute M_RPD_Summary_Entity6 request6,
			@ModelAttribute M_RPD_Summary_Entity7 request7, @ModelAttribute M_RPD_Summary_Entity8 request8,
			@ModelAttribute M_RPD_Summary_Entity9 request9

	) {

		try {
			System.out.println("came to single controller");
			request1.setReportDate(asondate);
			request2.setReportDate(asondate);
			request3.setReportDate(asondate);
			request4.setReportDate(asondate);
			request5.setReportDate(asondate);
			request6.setReportDate(asondate);
			request7.setReportDate(asondate);
			request8.setReportDate(asondate);
			request9.setReportDate(asondate);

			BRRS_M_RPD_ReportService.updateReport1(request1);
			BRRS_M_RPD_ReportService.updateReport2(request2);
			BRRS_M_RPD_ReportService.updateReport3(request3);
			BRRS_M_RPD_ReportService.updateReport4(request4);
			BRRS_M_RPD_ReportService.updateReport5(request5);
			BRRS_M_RPD_ReportService.updateReport6(request6);
			BRRS_M_RPD_ReportService.updateReport7(request7);
			BRRS_M_RPD_ReportService.updateReport8(request8);
			BRRS_M_RPD_ReportService.updateReport9(request9);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	/*@RequestMapping(value = "/updateReportMDISB1", method = { RequestMethod.GET, RequestMethod.POST })
	
	 * @ResponseBody
	 * 
	 * public ResponseEntity<String> updateAllReports(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute MDISB1_Summary_Entity_Manual request1
	 * 
	 * ) { try {
	 * 
	 * // set date into all 4 entities request1.setReport_date(asondate);
	 * 
	 * // call services BRRS_MDISB1_ReportService.updateReport(request1);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed: " + e.getMessage()); } }
	 */


	// ============================================================
	// MDISB1 - UPDATE ALL (MAKER MODIFICATION)
	// SEND DATA TO CHECKER APPROVAL
	// ============================================================

	@Autowired
	BRRS_MDISB1_ReportService brrsMDISB1ReportService;

	@PostMapping("/MDISB1updateAll")
	@ResponseBody
	public ResponseEntity<String> updateMDISB1(
	        @RequestParam("asondate")
	        @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
	        @RequestParam Map<String, String> allParams) {

	    try {
	        System.out.println("======================================");
	        System.out.println("MDISB1 CONTROLLER STARTED");
	        System.out.println("Report Date: " + asondate);
	        System.out.println("======================================");

	        brrsMDISB1ReportService.updateReport1(asondate, allParams);

	        return ResponseEntity.ok("MDISB1 Modification Saved Successfully");

	    } catch (Exception e) {
	        e.printStackTrace();

	        return ResponseEntity.badRequest().body(
	                "Update Failed : " + e.getMessage());
	    }
	}

	/*
	 * //@RequestMapping(value = "/updateReportLA2", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @PostMapping("/LA2updateAll")
	 * 
	 * @ResponseBody public ResponseEntity<String> updateLA2AllReports(
	 * 
	 * @RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
	 * 
	 * @RequestParam Map<String, String> allParams) { try {
	 * System.out.println("Came to LA2 controller");
	 * 
	 * LA2reportService.updateDetailFromForm(asondate, allParams);
	 * 
	 * return ResponseEntity.ok("Detail Updated Successfully"); } catch (Exception
	 * e) { e.printStackTrace(); return ResponseEntity
	 * .status(HttpStatus.INTERNAL_SERVER_ERROR) .body("Update Failed: " +
	 * e.getMessage()); } }
	 */

	/*@RequestMapping(value = "/updateReportMDISB2", method = { RequestMethod.GET, RequestMethod.POST })
	
	 * @ResponseBody
	 * 
	 * public ResponseEntity<String> updateAllReports(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute MDISB2_Summary_Entity_Manual request1
	 * 
	 * ) { try {
	 * 
	 * // set date into all 4 entities request1.setReport_date(asondate);
	 * 
	 * // call services BRRS_MDISB2_ReportService.updateReport(request1);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed: " + e.getMessage()); } }
	 */

	/*
	 * @PostMapping("/MDISB2updateAll")
	 * 
	 * @ResponseBody public ResponseEntity<String>
	 * updateMDISB2(@RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @RequestParam Map<String, String> allParams) {
	 * 
	 * try { System.out.println("Came to MDISB2 controller");
	 * 
	 * BRRS_MDISB2_ReportService.updateDetailFromForm(asondate, allParams);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed : " + e.getMessage()); } }
	 */
	
	// ============================================================
		// MDISB2 - UPDATE ALL (MAKER MODIFICATION)
		// SEND DATA TO CHECKER APPROVAL
		// ============================================================

		@Autowired
		BRRS_MDISB2_ReportService brrsMDISB2ReportService;

		@PostMapping("/MDISB2updateAll")
		@ResponseBody
		public ResponseEntity<String> updateMDISB2(
		        @RequestParam("asondate")
		        @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
		        @RequestParam Map<String, String> allParams) {

		    try {
		        System.out.println("======================================");
		        System.out.println("MDISB2 CONTROLLER STARTED");
		        System.out.println("Report Date: " + asondate);
		        System.out.println("======================================");

		        brrsMDISB2ReportService.updateReport1(asondate, allParams);

		        return ResponseEntity.ok("MDISB2 Modification Saved Successfully");

		    } catch (Exception e) {
		        e.printStackTrace();

		        return ResponseEntity.badRequest().body(
		                "Update Failed : " + e.getMessage());
		    }
		}


		// ============================================================
				// MDISB3 - UPDATE ALL (MAKER MODIFICATION)
				// SEND DATA TO CHECKER APPROVAL
				// ============================================================

				@Autowired
				BRRS_MDISB3_ReportService brrsMDISB3ReportService;

				@PostMapping("/MDISB3updateAll")
				@ResponseBody
				public ResponseEntity<String> updateMDISB3(
				        @RequestParam("asondate")
				        @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
				        @RequestParam Map<String, String> allParams) {

				    try {
				        System.out.println("======================================");
				        System.out.println("MDISB3 CONTROLLER STARTED");
				        System.out.println("Report Date: " + asondate);
				        System.out.println("======================================");

				        brrsMDISB3ReportService.updateReport1(asondate, allParams);

				        return ResponseEntity.ok("MDISB3 Modification Saved Successfully");

				    } catch (Exception e) {
				        e.printStackTrace();

				        return ResponseEntity.badRequest().body(
				                "Update Failed : " + e.getMessage());
				    }
				}

	@Autowired
	BRRS_SCH_17_New_Service BRRS_SCH_17_New_Service;

	@RequestMapping(value = "/SCH_17_Newupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateSCH17NewReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute SCH_17_Manual_Summary_Entity1 request) {

		try {
			System.out.println("came to single controller");

			// ? set the asondate into entity
			request.setReport_date(asondate);

			// call services
			BRRS_SCH_17_New_Service.updateSCH17NewReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_SCH_17_ReportService brrs_sch_17_reportservice;

	/*
	 * @RequestMapping(value = "/SCH_17updateAll", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReport(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute SCH_17_Manual_Summary_Entity request) {
	 * 
	 * try { System.out.println("came to single controller");
	 * 
	 * // ? set the asondate into entity request.setReport_date(asondate);
	 * 
	 * // call services brrs_sch_17_reportservice.updateReport(request);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Update Failed: " + e.getMessage()); } }
	 */

	@PostMapping("/SCH_17updateAll")
	@ResponseBody
	public ResponseEntity<String> updateSCH17(@RequestParam @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam Map<String, String> allParams) {

		try {
			System.out.println("Came to SCH-17 controller");

			brrs_sch_17_reportservice.updateDetailFromForm(asondate, allParams);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	@Autowired
	BRRS_FORMAT_II_ReportService brrs_FORMAT_II_reportservice;

	@RequestMapping(value = "/FORMAT_IIupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute BRRS_FORMAT_II_ReportService.FORMAT_II_Summary_Entity request1) {
		try {
			System.out.println("Came to FORMAT_IIupdateAll controller: type=" + type + ", version=" + version
					+ ", entry=" + entry);

			// set date into entity
			request1.setReport_date(asondate);

			// version arrives as String, entity expects BigDecimal
			if (version != null && !version.trim().isEmpty()) {
				try {
					request1.setReport_version(new java.math.BigDecimal(version.trim()));
				} catch (NumberFormatException nfe) {
					return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid version value: " + version);
				}
			}

			// call service
			ResponseEntity<?> response = brrs_FORMAT_II_reportservice.updateReport(request1, type, version, entry);

			return ResponseEntity.status(response.getStatusCode()).body(String.valueOf(response.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_Q_SMME_DEP_ReportService BRRS_Q_SMME_DEP_ReportService;

	@RequestMapping(value = "/Q_SMME_DEPupdate", method = { RequestMethod.GET, RequestMethod.POST })

	@ResponseBody
	public ResponseEntity<String> updateReport(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_Q_SMME_DEP_ReportService.Q_SMME_DEP_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			// ? set the asondate into entity

			request.setReport_date(asondate);

			BRRS_Q_SMME_DEP_ReportService.updateQSmmeDepReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateQ_SMME_DEP_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_Q_SMME_DEP_ReportService.Q_SMME_DEP_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			BRRS_Q_SMME_DEP_ReportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_BOP_ReportService BRRS_M_BOP_ReportService;

	@Autowired
	BRRS_M_LCR_ReportService BRRS_M_LCR_ReportService;

	@RequestMapping(value = "/M_LCRupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportM_LCR(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_LCR_ReportService.M_LCR_Summary_Entity request) {

		try {
			System.out.println("came to M_LCR update controller");

			request.setREPORT_DATE(asondate);

			BRRS_M_LCR_ReportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_NSFR_ReportService BRRS_NSFR_ReportService;

	@RequestMapping(value = "/NSFRupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportNSFR(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_NSFR_ReportService.NSFR_Summary_Entity request) {

		try {
			System.out.println("came to NSFR update controller");

			request.setReport_date(asondate);

			BRRS_NSFR_ReportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/M_BOPupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_BOP_ReportService.M_BOP_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			if (asondate != null) {
				request.setReport_date(asondate);
			}

			// call services
			BRRS_M_BOP_ReportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_BOP_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_BOP_ReportService.M_BOP_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			BRRS_M_BOP_ReportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateM_BOP_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_BOP_Summary_Entity request, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReport_date(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReport_date()); }
	 * 
	 * // Call service to create a new versioned row
	 * BRRS_M_BOP_ReportService.updateReportResub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	BRRS_M_SECA_ReportService BRRS_M_SECA_reportservice;

	// =========================================================
	// MAKER: Save edits to MOD table
	// =========================================================
	@RequestMapping(value = "/MSECAupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_SECA_Summary_Entity request) {

		try {
			System.out.println("came to M_SECA maker controller");
			request.setReportDate(asondate);
			BRRS_M_SECA_reportservice.updateReport(request); // MOD path
			return ResponseEntity.ok("Modification saved. Pending checker verification.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// CHECKER: Verify pending M_SECA modification
	// =========================================================
	@RequestMapping(value = "/verifyM_SECA", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyM_SECA(@RequestParam("auditId") Long auditId) {

		try {
			System.out.println("came to M_SECA checker controller, auditId = " + auditId);
			auditService.verifyAndTransferReport(auditId); // MOD → LIVE
			return ResponseEntity.ok("M_SECA Verified & Transferred Successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Verification Failed: " + e.getMessage());
		}
	}

	// =========================================================
	// RESUB (unchanged)
	// =========================================================
	@RequestMapping(value = "/UpdateM_SECA_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportResub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_SECA_Resub_Summary_Entity request) {

		try {
			System.out.println("came to M_SECA resub controller");
			request.setReportDate(asondate);
			BRRS_M_SECA_reportservice.updateReportResub(request);
			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}
	// @RequestMapping(value = "/updateMLA4", method = { RequestMethod.GET,
	// RequestMethod.POST })
	// @ResponseBody
	// public String updateMLA4(@ModelAttribute M_LA4_Detail_Entity Data) {
	// System.out.println("Came to Controller ");
	// System.out.println("Received update for ACCT_NO: " + Data.getAcct_number());
	// // System.out.println("sanction value: " + Data.getSanction_limit());
	// System.out.println("balance value: " + Data.getAcct_balance_in_pula());
	//
	// boolean updated = brrs_M_LA4_ReportService.updateProvision(Data);
	//
	// if (updated) {
	// return "M_LA4 Detail updated successfully!";
	// } else {
	// return "Record not found for update!";
	// }
	// }
	//
	// @Autowired
	// private BRRS_M_LA4_Detail_Repo M_LA4_Detail_Repo;
	//
	// @RequestMapping(value = "/MLA4_Detail", method = { RequestMethod.GET,
	// RequestMethod.POST })
	// public String showMLA4Detail(@RequestParam(required = false) String formmode,
	// @RequestParam(required = false) String acctNo, @RequestParam(required =
	// false) BigDecimal sanction_limit,
	// @RequestParam(required = false) BigDecimal acct_balance_in_pula, Model model)
	// {
	//
	// M_LA4_Detail_Entity la4Entity = M_LA4_Detail_Repo.findByAcctnumber(acctNo);
	//
	// if (la4Entity != null) {
	//
	// if (acct_balance_in_pula != null) {
	// la4Entity.setAcct_balance_in_pula(acct_balance_in_pula);
	// }
	//
	// if (sanction_limit != null || acct_balance_in_pula != null) {
	// M_LA4_Detail_Repo.save(la4Entity);
	// System.out.println("Updated Sanction Limit / Account Balance for ACCT_NO: " +
	// acctNo);
	// }
	//
	// Date reportDate = la4Entity.getReport_date();
	// SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy");
	// String formattedDate = formatter.format(reportDate);
	// model.addAttribute("asondate", formattedDate);
	// }
	//
	// model.addAttribute("displaymode", "edit");
	// model.addAttribute("formmode", "edit");
	// model.addAttribute("Data", la4Entity);
	//
	// return "BRRS/M_LA4";
	// }
	//
	//

	// Resubmission
	@Autowired
	BRRS_M_SRWA_12E_ReportService M_SRWA_12Eservice;

	@RequestMapping(value = "/updateSRWA12EAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_SRWA_12E_ReportService.M_SRWA_12E_LTV_Summary_Entity request,
			HttpServletRequest req) {

		try {
			System.out.println("Came to M_SRWA_12E update controller");

			if (asondate != null) {
				request.setReport_date(asondate);
			}

			M_SRWA_12Eservice.updateReport(request);
			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_SRWA_12E_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(value = "version", required = false) String version,

			@RequestParam(value = "entry", required = false, defaultValue = "YES") String entry,

			@ModelAttribute BRRS_M_SRWA_12E_ReportService.M_SRWA_12E_LTV_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			// Maker gate (MAN/ADMIN allowed as dual-role), same as the other maker endpoints
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);
			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_SRWA_12E resubmissions. Current role: " + role);
			}

			ResponseEntity<?> result = M_SRWA_12Eservice.updateResubReport(request, version, entry);

			return ResponseEntity.status(result.getStatusCode()).body(String.valueOf(result.getBody()));

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_SRWA_12H_ReportService M_SRWA_12Hservice;

	@RequestMapping(value = "/UpdateM_SRWA_12H", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_SRWA_12H_Summary_Entity request, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ MAKER gate — MAN/ADMIN allowed as dual-role
			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_SRWA_12H modifications. Current role: " + role);
			}

			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("came to M_SRWA_12H maker controller, asondate=" + asondate + ", role=" + role);

			request.setReportDate(asondate);

			// ⚠️ Writes ONLY to BRRS_M_SRWA_12H_MOD_SUMMARYTABLE. Live tables untouched.
			M_SRWA_12Hservice.updateReport(request);

			return ResponseEntity.ok("Modification saved. Pending Checker verification.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/verifyAuditSRWA12H", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditSRWA12H(@RequestParam("auditId") Long auditId, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ CHECKER gate — MAN/ADMIN allowed
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_SRWA_12H. Current role: " + role);
			}

			System.out.println("came to verifyAuditSRWA12H (CHECKER) for auditId=" + auditId + ", role=" + role);

			// Dispatches to AuditService.transferMSRWA12HData(auditRecord)
			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/approveSRWA12H", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveSRWA12H(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ CHECKER gate — MAN/ADMIN allowed
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can approve M_SRWA_12H. Current role: " + role);
			}
			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("came to approveSRWA12H (CHECKER) for date: " + asondate + ", role=" + role);

			// ⚠️ Requires BRRS_M_SRWA_12H_ReportService.approveReport(Date)
			M_SRWA_12Hservice.approveReport(asondate);

			return ResponseEntity.ok("Approved successfully — MOD values transferred to live tables.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approval Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_SRWA_12H_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_SRWA_12H_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// 1️⃣ SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			// =====================================================
			// 2️⃣ CALL YOUR SERVICE
			// =====================================================

			M_SRWA_12Hservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_Q_BRANCHNET_ReportService QBRANCHNET_service;

	@RequestMapping(value = "/Q_BRANCHNETupdateAll", method = { RequestMethod.GET, RequestMethod.POST })

	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute Q_BRANCHNET_Summary_Entity request1) {
		try {

			System.out.println("Came to single controller");

			if (asondate != null) {
				request1.setReport_date(asondate);
			}

			QBRANCHNET_service.updateQBranchnetReport(request1); //
//			  QBRANCHNET_service.QBranchnetUpdate2(request1); //
//			  QBRANCHNET_service.QBranchnetUpdate3(request1); //
//			  QBRANCHNET_service.QBranchnetUpdate4(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateQ_BRANCHNETReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_Q_BRANCHNET_ReportService.Q_BRANCHNET_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			QBRANCHNET_service.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_IS_ReportService M_IS_Service;

	@RequestMapping(value = "/M_ISupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute BRRS_M_IS_ReportService.M_IS_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_IS_ReportService.M_IS_Summary_Entity2 request2, HttpServletRequest req) {
		try {
			System.out.println(
					"Came to M_ISupdateAll controller: type=" + type + ", version=" + version + ", entry=" + entry);

			if (asondate == null && req != null) {
				String rawDate = req.getParameter("asondate");
				if (rawDate != null && !rawDate.trim().isEmpty()) {
					String[] formats = { "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "dd-MMM-yyyy", "yyyy/MM/dd" };
					for (String fmt : formats) {
						try {
							asondate = new SimpleDateFormat(fmt).parse(rawDate.trim());
							break;
						} catch (Exception ignored) {
						}
					}
				}
			}

			// set date into all entities
			if (request1 != null) {
				request1.setReport_date(asondate);
				if (version != null && !version.isEmpty()) {
					request1.setReport_version(version);
				}
			}
			if (request2 != null) {
				request2.setReport_date(asondate);
				if (version != null && !version.isEmpty()) {
					request2.setReport_version(version);
				}
			}

			// call services
			ResponseEntity<?> response = M_IS_Service.updateReport(request1, request2, type, version, entry);

			return ResponseEntity.status(response.getStatusCode()).body(String.valueOf(response.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateM_OB_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_OB_Summary_Entity request, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReportDate(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReportDate()); }
	 * 
	 * // Call service to create a new versioned row
	 * BRRS_M_OB_reportservice.updateReportReSub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */

	@Autowired
	private BRRS_M_TBS_ReportService BRRS_M_TBS_reportservice;

	@RequestMapping(value = "/M_TBSupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_TBS_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setReportDate(asondate);

			// call services

			BRRS_M_TBS_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_TBS_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_TBS_Resub_Summary_Entity request, HttpServletRequest req) {

		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				// Set the asondate into the entity
				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			// Call service to create a new versioned row
			BRRS_M_TBS_reportservice.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_CA7_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_CA7_ReportService.M_CA7_RESUB_Summary_Entity request1, HttpServletRequest req) {

		try {
			System.out.println("Came to Resub Controller");

			if (asondate != null) {
				request1.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			} else {
				System.out.println("Asondate parameter is null; using entity value: " + request1.getReportDate());
			}

			// Call service to create a new versioned row
			M_CA7_ReportService.updateResubReport(request1);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_GP_ReportService BRRS_M_GP_ReportService;

	@RequestMapping(value = "/M_GPupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport1(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_GP_ReportService.M_GP_Summary_Entity request

	) {

		try {
			System.out.println("came to single controller");
			request.setReport_date(asondate);

			BRRS_M_GP_ReportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_GP_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_GP_ReportService.M_GP_RESUB_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			// =====================================================
			// SET REPORT DATE
			// =====================================================

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			// =====================================================
			// CALL YOUR SERVICE
			// =====================================================

			BRRS_M_GP_ReportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

//	@RequestMapping(value = "/UpdateM_GP_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
//	@ResponseBody
//	public ResponseEntity<String> updateReportReSub(
//			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
//			@ModelAttribute M_GP_Summary_Entity request,
//			HttpServletRequest req) {
//
//		try {
//			System.out.println("Came to Resub Controller");
//
//			if (asondate != null) {
//				// Set the asondate into the entity
//				request.setReportDate(asondate);
//				System.out.println("Set Report Date: " + asondate);
//			} else {
//				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
//			}
//
//			// Call service to create a new versioned row
//			BRRS_M_GP_ReportService.updateReportReSub(request);
//
//			return ResponseEntity.ok("Resubmission Updated Successfully");
//
//		} catch (Exception e) {
//			e.printStackTrace();
//			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
//					.body("Resubmission Update Failed: " + e.getMessage());
//		}
//	}

	@Autowired
	private BRRS_M_LARADV_ReportService LARADVreportService;

	@RequestMapping(value = "/LARADVupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_LARADV_Summary_Entity1 request1, @ModelAttribute M_LARADV_Summary_Entity2 request2,
			@ModelAttribute M_LARADV_Summary_Entity3 request3, @ModelAttribute M_LARADV_Summary_Entity4 request4,
			@ModelAttribute M_LARADV_Summary_Entity5 request5) {
		try {

			// set date into all 4 entities
			request1.setReport_date(asondate);
			request2.setReport_date(asondate);
			request3.setReport_date(asondate);
			request4.setReport_date(asondate);
			request5.setReport_date(asondate);

			// call services
			LARADVreportService.updateReport(request1);
			LARADVreportService.updateReport2(request2);
			LARADVreportService.updateReport3(request3);
			LARADVreportService.updateReport4(request4);
			LARADVreportService.updateReport5(request5);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateLARADV_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_LARADV_Resub_Summary_Entity1 request1,
			@ModelAttribute M_LARADV_Resub_Summary_Entity2 request2,
			@ModelAttribute M_LARADV_Resub_Summary_Entity3 request3,
			@ModelAttribute M_LARADV_Resub_Summary_Entity4 request4,
			@ModelAttribute M_LARADV_Resub_Summary_Entity5 request5, HttpServletRequest req) {

		try {
			System.out.println("Came to Q_BRANCHNET Resub Controller");

			if (asondate != null) {
				request1.setReport_date(asondate);
				request2.setReport_date(asondate);
				request3.setReport_date(asondate);
				request4.setReport_date(asondate);
				request5.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);
			}

			// call services
			LARADVreportService.updateReport6(request1);
			LARADVreportService.updateReport7(request2);
			LARADVreportService.updateReport8(request3);
			LARADVreportService.updateReport9(request4);
			LARADVreportService.updateReport10(request5);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Q_LARADV Resubmission Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_CA6_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date asondate, // ✅ ISO format
			@RequestParam(required = false) String type,
			@ModelAttribute BRRS_M_CA6_ReportService.M_CA6_RESUB_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_CA6_ReportService.M_CA6_RESUB_Summary_Entity2 request2, HttpServletRequest req) {

		try {
			System.out.println("Came to M_CA6 Resub Controller");

			if (asondate != null) {
				request1.setReportDate(asondate);
				request2.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			}

			// Call service
			BRRS_M_CA6_ReportService.updateResubReport(request1, request2);
			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_CA6 Resubmission Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_RPD_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_RPD_Summary_Entity1 request1, @ModelAttribute M_RPD_Summary_Entity2 request2,
			@ModelAttribute M_RPD_Summary_Entity3 request3, @ModelAttribute M_RPD_Summary_Entity4 request4,
			@ModelAttribute M_RPD_Summary_Entity5 request5,

			@ModelAttribute M_RPD_Summary_Entity6 request6, @ModelAttribute M_RPD_Summary_Entity7 request7,
			@ModelAttribute M_RPD_Summary_Entity8 request8, @ModelAttribute M_RPD_Summary_Entity9 request9,
			HttpServletRequest req) {

		try {
			System.out.println("Came to RPD Resub Controller");

			if (asondate != null) {
				request1.setReportDate(asondate);
				request2.setReportDate(asondate);
				request3.setReportDate(asondate);
				request4.setReportDate(asondate);
				request5.setReportDate(asondate);
				request6.setReportDate(asondate);
				request7.setReportDate(asondate);
				request8.setReportDate(asondate);
				request9.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			}

			// Call service
			BRRS_M_RPD_ReportService.updateReportReSub(request1, request2, request3, request4, request5, request6,
					request7, request8, request9);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_RPD Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_GMIRT_ReportService brrs_m_gmirt_reportservice;

	@RequestMapping(value = "/M_GMIRTupdate", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_GMIRT_Summary_Entity summary, @ModelAttribute M_GMIRT_Detail_Entity detail,
			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ MAKER gate — MAN/ADMIN allowed (dual-role, same policy as M-FAS/M-SIR/etc.)
			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_GMIRT modifications. Current role: " + role);
			}
			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("M_GMIRT MAKER controller — date=" + asondate + ", role=" + role);

			summary.setReport_date(asondate);
			detail.setReport_date(asondate);

			// Maker writes to MOD (BRRS_M_GMIRT_MOD_SUMMARYTABLE) only.
			// Live summary is untouched until the Checker verifies.
			brrs_m_gmirt_reportservice.updateReport(summary);

			// Detail remains a direct mirror (no Maker–Checker on detail for GMIRT).
			brrs_m_gmirt_reportservice.updateDetail(detail);

			return ResponseEntity.ok("Modification saved. Pending Checker verification.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// ─────────────────────────────────────────────────────────
	// M_GMIRT — CHECKER: verify a pending maker submission
	// Routed through AuditService → transferGMIRTData
	// ─────────────────────────────────────────────────────────
	@RequestMapping(value = "/verifyAuditM_GMIRT", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditM_GMIRT(@RequestParam("auditId") Long auditId, HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// ✅ CHECKER gate — MAN/ADMIN allowed (dual-role, same policy)
			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_GMIRT. Current role: " + role);
			}

			System.out.println("M_GMIRT CHECKER verify — auditId=" + auditId + ", role=" + role);

			// Dispatches to AuditService.transferGMIRTData(auditRecord):
			// MOD → live summary, flip MOD flags, run procedure (or inline recompute)
			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_GMIRT_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateGMIRTReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute M_GMIRT_RESUB_Summary_Entity request1, HttpServletRequest req) {

		try {
			System.out.println("Came to M_GMIRT Resub Controller: type=" + type + ", version=" + version + ", entry="
					+ entry + ", asondate=" + asondate);

			if (asondate != null) {
				request1.setReport_date(asondate);
			}
			if (request1.getReport_date() == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			// entry = YES -> modify the highest version in place
			// entry = NO  -> regenerate as a new version (highest + 1), old versions preserved
			ResponseEntity<?> response = brrs_m_gmirt_reportservice.updateResubReport(request1, version, entry);

			return ResponseEntity.status(response.getStatusCode()).body(String.valueOf(response.getBody()));

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	/*
	 * @RequestMapping(value = "/UpdateM_TBS_ReSub", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_TBS_Summary_Entity request, HttpServletRequest req) {
	 * 
	 * try { System.out.println("Came to Resub Controller");
	 * 
	 * if (asondate != null) { // Set the asondate into the entity
	 * request.setReportDate(asondate); System.out.println("Set Report Date: " +
	 * asondate); } else {
	 * System.out.println("Asondate parameter is null; using entity value: " +
	 * request.getReportDate()); }
	 * 
	 * // Call service to create a new versioned row
	 * BRRS_M_TBS_ReportService.updateReportReSub(request);
	 * 
	 * return ResponseEntity.ok("Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("Resubmission Update Failed: " + e.getMessage()); } }
	 */
	
	@RequestMapping(value = "/UpdateM_SRWA_12B_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
@ResponseBody
public ResponseEntity<String> updateReportReSubAll(
        @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
        @RequestParam(value = "version", required = false) BigDecimal version,
        @ModelAttribute M_SRWA_12B_Summary_Entity1 request1, @ModelAttribute M_SRWA_12B_Summary_Entity2 request2,
        @ModelAttribute M_SRWA_12B_Summary_Entity3 request3, @ModelAttribute M_SRWA_12B_Summary_Entity4 request4,
        @ModelAttribute M_SRWA_12B_Summary_Entity5 request5, @ModelAttribute M_SRWA_12B_Summary_Entity6 request6,
        @ModelAttribute M_SRWA_12B_Summary_Entity7 request7, @ModelAttribute M_SRWA_12B_Summary_Entity8 request8,
        HttpServletRequest req) {
    try {
        System.out.println("Came to M_SRWA_12B Resub Controller");

        if (asondate != null) {
            request1.setReportDate(asondate);
            request2.setReportDate(asondate);
            request3.setReportDate(asondate);
            request4.setReportDate(asondate);
            request5.setReportDate(asondate);
            request6.setReportDate(asondate);
            request7.setReportDate(asondate);
            request8.setReportDate(asondate);
            System.out.println("🗓 Set Report Date: " + asondate);
        }

        // The service only allows the latest version to be modified, so version is mandatory
        if (version == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("REPORT_VERSION was not supplied for the resubmission.");
        }

        brrs_m_srwa_12b_reportservice.updateReportReSub(version, request1, request2, request3, request4,
                request5, request6, request7, request8);

        return ResponseEntity.ok("Resubmission Updated Successfully");
    } catch (Exception e) {
        e.printStackTrace();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("M_SRWA_12B Resubmission Update Failed: " + e.getMessage());
    }
}

	@RequestMapping(value = "/NOSVOSupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> NOSVOSupdateAll(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP1 request1,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP2 request2,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP3 request3,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP4 request4,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP5 request5) {

		try {

			// Set report date into all entities
			request1.setREPORT_DATE(asondate);
			request2.setREPORT_DATE(asondate);
			request3.setREPORT_DATE(asondate);
			request4.setREPORT_DATE(asondate);
			request5.setREPORT_DATE(asondate);

			// Call common service method
			BRRS_M_NOSVOS_ReportService.updateNosvosReport(request1);
			BRRS_M_NOSVOS_ReportService.updateNosvosReport(request2);
			BRRS_M_NOSVOS_ReportService.updateNosvosReport(request3);
			BRRS_M_NOSVOS_ReportService.updateNosvosReport(request4);
			BRRS_M_NOSVOS_ReportService.updateNosvosReport(request5);

			return ResponseEntity.ok("All Reports Updated Successfully.Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/NOSVOSupdateAll_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> NOSVOSupdateAllResub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP1ResbuSummaryEntity request1,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP2ResbuSummaryEntity request2,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP3ResbuSummaryEntity request3,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP4ResbuSummaryEntity request4,
			@ModelAttribute BRRS_M_NOSVOS_ReportService.BrrsMNosvosP5ResbuSummaryEntity request5) {
		try {

			// set date into all 4 entities
			request1.setREPORT_DATE(asondate);
			request2.setREPORT_DATE(asondate);
			request3.setREPORT_DATE(asondate);
			request4.setREPORT_DATE(asondate);
			request5.setREPORT_DATE(asondate);

			// call services
			BRRS_M_NOSVOS_ReportService.updateReportResub(request1);
			BRRS_M_NOSVOS_ReportService.updateReport2Resub(request2);
			BRRS_M_NOSVOS_ReportService.updateReport3Resub(request3);
			BRRS_M_NOSVOS_ReportService.updateReport4Resub(request4);
			BRRS_M_NOSVOS_ReportService.updateReport5Resub(request5);

			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_GALOR_ReportService m_galor_ReportService;

	@RequestMapping(value = "/_M_GALORupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_GALOR_ReportService.M_GALOR_Manual_Summary_Entity request1) {
		try {
			System.out.println("Came to single controller");

			// set date into entities
			request1.setReport_date(asondate);

			// call services
			m_galor_ReportService.updateReport(request1);

			return ResponseEntity.ok(" Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_DEP3_ReportService BRRS_M_DEP3_reportservice;

	@RequestMapping(value = "/MDEP3updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_DEP3_Summary_Entity request1

	) {
		try {
			System.out.println("Came to single controller");

			// set date into entities
			request1.setReportDate(asondate);

			// call services
			BRRS_M_DEP3_reportservice.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// Resubmission (entry: YES = Modify only, NO = Regenerate). The Maker-Checker endpoint above is not touched.
	// ---------------------------------------------------------------
	// M_DEP3 - monthly FCY spread screen (Buy = Mid - spread, Sell = Mid + spread)
	// Maker and Checker (and MAN/ADMIN) can open and save; there is no approval step.
	// ---------------------------------------------------------------
	@RequestMapping(value = "/MDEP3Spread", method = RequestMethod.GET)
	public ModelAndView mdep3SpreadPage(HttpServletRequest req) {
		String userid = (String) req.getSession().getAttribute("USERID");
		String role = userid != null ? userProfileRep.getUserRole(userid) : null;

		// Rendered by the M_DEP3 page itself (displaymode = spread)
		ModelAndView mv = new ModelAndView("BRRS/M_DEP3");
		mv.addObject("displaymode", "spread");
		mv.addObject("reportid", "M_DEP3");
		mv.addObject("asondate", "");
		mv.addObject("currencies", BRRS_M_DEP3_ReportService.DEP3_SPREAD_CURRENCIES);
		mv.addObject("canSave", isMaker(role) || isChecker(role));
		mv.addObject("role", role);
		return mv;
	}

	@RequestMapping(value = "/MDEP3SpreadData", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<?> mdep3SpreadData(@RequestParam("month") String month) {
		try {
			return ResponseEntity.ok(BRRS_M_DEP3_reportservice.getDep3Spreads(BRRS_M_DEP3_reportservice.dep3SpreadMonthEnd(month)));
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body(e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Could not load spreads: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/MDEP3SpreadSave", method = RequestMethod.POST)
	@ResponseBody
	public ResponseEntity<String> mdep3SpreadSave(@RequestParam("month") String month,
			@RequestParam Map<String, String> params, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userid != null ? userProfileRep.getUserRole(userid) : null;

			if (!(isMaker(role) || isChecker(role))) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker or Checker can change M_DEP3 spreads. Current role: " + role);
			}

			java.util.Map<String, String> spreads = new java.util.LinkedHashMap<>();
			for (String ccy : BRRS_M_DEP3_ReportService.DEP3_SPREAD_CURRENCIES) {
				spreads.put(ccy, params.get("spread_" + ccy));
			}

			BRRS_M_DEP3_reportservice.saveDep3Spreads(BRRS_M_DEP3_reportservice.dep3SpreadMonthEnd(month), spreads, userid);
			return ResponseEntity.ok("Spreads saved. Re-run the M_DEP3 report for this month to apply them.");
		} catch (IllegalArgumentException e) {
			return ResponseEntity.badRequest().body(e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Save failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateMDEP3ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateDEP3ReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry,
			@ModelAttribute M_DEP3_Summary_Entity request1) {
		try {
			System.out.println("Came to M_DEP3 Resub controller: type=" + type + ", version=" + version + ", entry=" + entry);
			request1.setReportDate(asondate);
			ResponseEntity<?> result = BRRS_M_DEP3_reportservice.updateResubReport(request1, version, entry);
			return ResponseEntity.status(result.getStatusCode()).body(String.valueOf(result.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_PD_ReportService BRRS_M_PD_reportservice;

	@RequestMapping(value = "/MPDupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_PD_Manual_Summary_Entity request1

	) {
		try {
			System.out.println("Came to single controller");

			// set date into entities
			request1.setReport_date(asondate);

			// call services
			BRRS_M_PD_reportservice.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_M_PI_ReportService BRRS_M_PI_reportservice;

	@RequestMapping(value = "/MPIupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_M_PI_ReportService.M_PI_Manual_Summary_Entity request1

	) {
		try {
			System.out.println("Came to single controller");

			// set date into entities
			request1.setREPORT_DATE(asondate);

			// call services
			BRRS_M_PI_reportservice.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// @GetMapping("/downloadExcel1")
	// public void downloadExcel(@RequestParam String asondate,
	// @RequestParam String fromdate,
	// @RequestParam String todate,
	// @RequestParam String currency,
	// @RequestParam String type,
	// @RequestParam String version,
	// @RequestParam String filename,
	// HttpServletResponse response) throws IOException, ParseException {

	// byte[] file = regreportServices.getConsolidatedDownloadFile(filename,
	// asondate, fromdate, todate, currency, type, version);

	// response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
	// response.setHeader("Content-Disposition", "attachment; filename=" + filename
	// + ".xlsx");
	// response.getOutputStream().write(file);
	// response.getOutputStream().flush();
	// }

	// @RequestMapping(value = "downloadConsolidatedExcel", method = {
	// RequestMethod.GET, RequestMethod.POST })
	// @ResponseBody
	// public ResponseEntity<ByteArrayResource> downloadConsolidatedExcel(
	// @RequestParam("asondate") String asondate,
	// @RequestParam("fromdate") String fromdate,
	// @RequestParam("todate") String todate,
	// @RequestParam("currency") String currency,
	// @RequestParam(value = "type", required = false) String type,
	// @RequestParam(value = "version", required = false) String version) {

	// byte[] excelData = regreportServices.generateConsolidatedExcel(asondate,
	// fromdate, todate, currency, type, version);

	// if (excelData == null || excelData.length == 0)
	// return ResponseEntity.noContent().build();

	// ByteArrayResource resource = new ByteArrayResource(excelData);
	// HttpHeaders headers = new HttpHeaders();
	// headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment;
	// filename=Consolidated_Report.xlsx");

	// return ResponseEntity.ok()
	// .headers(headers)
	// .contentLength(excelData.length)
	// .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
	// .body(resource);
	// }

	@RequestMapping(value = "downloaddetailpdf", method = { RequestMethod.GET, RequestMethod.POST })
	public void detailDownloadpdf(HttpServletResponse response, @RequestParam("reportid") String reportid,
			@RequestParam("asondate") String asondate, @RequestParam("fromdate") String fromdate,
			@RequestParam("todate") String todate, @RequestParam("currency") String currency,
			@RequestParam(value = "subreportid", required = false) String subreportid,
			@RequestParam(value = "secid", required = false) String secid,
			@RequestParam(value = "dtltype", required = false) String dtltype,
			@RequestParam(value = "reportingTime", required = false) String reportingTime,
			@RequestParam(value = "filename", required = false) String filename,
			@RequestParam(value = "instancecode", required = false) String instancecode,
			@RequestParam(value = "filter", required = false) String filter,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) BigDecimal version)
			throws SQLException, FileNotFoundException {
		System.out.println("Control");

		try {
			byte[] pdfBytes = regreportServices.getPdfDownloadFile(reportid, filename, asondate, fromdate, todate,
					currency, subreportid, secid, dtltype, type, version);

			// Write PDF to response
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"report.pdf\"");
			response.setContentLength(pdfBytes.length);

			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}
		} catch (Exception e) {
			logger.error("Controller ERROR: A critical error occurred during file generation.", e);
		}
	}

	@Autowired
	BRRS_M_DEP4_ReportService BRRS_M_DEP4_ReportService;

	/* -------------------- UPDATE REPORT -------------------- */

	@RequestMapping(value = "/M_DEP4_updateAll", method = RequestMethod.POST)
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute M_DEP4_Summary_Entity1 request1, @ModelAttribute M_DEP4_Summary_Entity2 request2,
			@ModelAttribute M_DEP4_Summary_Entity3 request3) {

		try {

			System.out.println("Came to M_DEP4 Update Controller");

			if (asondate != null) {
				request1.setReportDate(asondate);
				request2.setReportDate(asondate);
				request3.setReportDate(asondate);

				System.out.println("Report Date Set : " + asondate);
			}

			// Call service methods
			BRRS_M_DEP4_ReportService.updateReport1(request1);
			BRRS_M_DEP4_ReportService.updateReport2(request2);
			BRRS_M_DEP4_ReportService.updateReport3(request3);

			return ResponseEntity.ok("M_DEP4 Modified Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("M_DEP4 Update Failed : " + e.getMessage());
		}
	}

	/*
	 * -------------------- RESUBMISSION --------------------
	 * 
	 * @RequestMapping(value = "/DEP4_ReSub", method = RequestMethod.POST)
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReportReSub(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute M_DEP4_Summary_Entity1 request1,
	 * 
	 * @ModelAttribute M_DEP4_Summary_Entity2 request2,
	 * 
	 * @ModelAttribute M_DEP4_Summary_Entity3 request3, HttpServletRequest req) {
	 * 
	 * try {
	 * 
	 * System.out.println("Came to M_DEP4 Resub Controller");
	 * 
	 * if (asondate != null) { request1.setReportDate(asondate);
	 * request2.setReportDate(asondate); request3.setReportDate(asondate);
	 * 
	 * System.out.println("Report Date Set : " + asondate); }
	 * 
	 * // Call Resub Service BRRS_M_DEP4_ReportService.updateReportReSub(request1,
	 * request2, request3);
	 * 
	 * return ResponseEntity.ok("M_DEP4 Resubmission Updated Successfully");
	 * 
	 * } catch (Exception e) {
	 * 
	 * e.printStackTrace();
	 * 
	 * return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
	 * .body("M_DEP4 Resubmission Update Failed : " + e.getMessage()); } }
	 */

	@Autowired
	BRRS_Q_FAS_ReportService brrs_Q_FAS_reportservice;

	@RequestMapping(value = "/Q_FASupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(value = "asondate", required = false) String asondateStr,
			@RequestParam(value = "todate", required = false) String todateStr,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "entry", required = false) String entry, @ModelAttribute Q_FAS_Summary_Entity request,
			HttpServletRequest req) {

		try {
			System.out.println("came to Q_FASupdateAll controller: type=" + type + ", version=" + version + ", entry="
					+ entry + ", asondate=" + asondateStr);

			Date parsedDate = null;
			String dateStr = (asondateStr != null && !asondateStr.trim().isEmpty()) ? asondateStr : todateStr;
			if (dateStr == null || dateStr.trim().isEmpty()) {
				dateStr = req.getParameter("asondate");
			}
			if (dateStr != null && !dateStr.trim().isEmpty()) {
				String[] patterns = { "dd/MM/yyyy", "dd-MMM-yyyy", "dd-MM-yyyy", "yyyy-MM-dd" };
				for (String pattern : patterns) {
					try {
						parsedDate = new SimpleDateFormat(pattern, Locale.ENGLISH).parse(dateStr.trim());
						break;
					} catch (Exception ignored) {
					}
				}
			}

			if (parsedDate != null) {
				request.setReportDate(parsedDate);
			}

			if (version != null && !version.isEmpty()) {
				try {
					request.setReportVersion(new BigDecimal(version));
				} catch (Exception ex) {
				}
			}

			// call services
			ResponseEntity<?> response = brrs_Q_FAS_reportservice.updateReport(request, type, version, entry);

			return ResponseEntity.status(response.getStatusCode()).body(String.valueOf(response.getBody()));
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}
	@RequestMapping(value = "/Q_FAS/checkDuplicateAcct", method = RequestMethod.GET)
	@ResponseBody
	public Map<String, Object> checkDuplicateAcctQFAS(@RequestParam("acctNo") String acctNo,
			@RequestParam(value = "asondate", required = false) String asondate,
			@RequestParam(value = "type", required = false) String type) {
		return brrs_Q_FAS_reportservice.checkDuplicateAcct(acctNo, asondate, type);
	}
	/*
	 * @Autowired BRRS_BDISB2_ReportService BRRS_BDISB2_ReportService;
	 * 
	 * @RequestMapping(value = "/BDISB2updateAll", method = { RequestMethod.GET,
	 * RequestMethod.POST })
	 * 
	 * @ResponseBody public ResponseEntity<String> updateReport(
	 * 
	 * @RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date
	 * asondate,
	 * 
	 * @ModelAttribute BDISB2_Summary_Entity request) {
	 * 
	 * try { System.out.println("came to single controller");
	 * 
	 * // ✅ set the asondate into entity request.setReportDate(asondate);
	 * 
	 * // call services BRRS_BDISB2_ReportService.updateReport(request);
	 * 
	 * return
	 * ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval."
	 * ); } catch (Exception e) { e.printStackTrace(); return
	 * ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).
	 * body("Update Failed: " + e.getMessage()); } }
	 */
	@Autowired
	private BRRS_BDISB2_ReportService BDISB2reportService;

	@RequestMapping(value = "/BDISB2updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_BDISB2_ReportService.BDISB2_Summary_Entity request) {

		try {

			if (asondate != null) {
				request.setREPORT_DATE(asondate);
			}

			BDISB2reportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateBDISB2_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute BRRS_BDISB2_ReportService.BDISB2_RESUB_Summary_Entity request1,

			HttpServletRequest req) {

		try {

			System.out.println("Came to BDISB2 Resub Controller");

			if (asondate != null) {
				request1.setREPORT_DATE(asondate);
			}

			BDISB2reportService.updateResubReport(request1);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("BDISB2 Resubmission Update Failed : " + e.getMessage());
		}
	}

	@Autowired
	BRRS_ADISB1_ReportService BRRS_ADISB1_ReportService;

	@PostMapping("/ADISB1updateAll")
	public ResponseEntity<String> updateReport(
			@RequestParam("asondate") @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam("type") String type, HttpServletRequest request) {

		try {

			System.out.println("Came to single controller. Type : " + type + " Date : " + asondate);

			// Checkers verify; they must not submit modifications
			String userid = (String) request.getSession().getAttribute("USERID");
			String role = userid != null ? userProfileRep.getUserRole(userid) : null;
			if (isCheckerOnly(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Checker cannot modify ADISB1. Current role: " + role);
			}

			boolean isResub = "RESUB".equalsIgnoreCase(type);

			Object entityInstance = isResub ? new BRRS_ADISB1_ReportService.ADISB1_Manual_Archival_Summary_Entity()
					: new BRRS_ADISB1_ReportService.ADISB1_Manual_Summary_Entity();

			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);

			binder.bind(request);

			// Set report date
			Method setDateMethod = entityInstance.getClass().getMethod("setReport_date", Date.class);

			setDateMethod.invoke(entityInstance, asondate);

			System.out.println("Entity Created : " + entityInstance.getClass().getSimpleName());

			boolean submitted = BRRS_ADISB1_ReportService.updateReport(entityInstance, type);

			// Resubmission is not part of the Maker-Checker flow (unchanged behaviour)
			if (isResub) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}
			if (!submitted) {
				return ResponseEntity.ok("No changes were made.");
			}
			return ResponseEntity.ok("Modification saved. Pending Checker verification.");

		} catch (Exception e) {

			e.printStackTrace();

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + root.getMessage());
		}
	}

	@Autowired
	BRRS_PL_SCHS_ReportService BRRS_PL_SCHS_ReportService;

	@RequestMapping(value = "/PL_SCHSupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam(required = false) String type,

			@ModelAttribute PL_SCHS_Summary_Entity request) {

		try {

			System.out.println("Came to PL SCHS Controller");
			System.out.println("Type : " + type);

			// Set report date
			request.setREPORT_DATE(asondate);

			// Call service
			BRRS_PL_SCHS_ReportService.updateReport(request, type);

			if ("RESUB".equalsIgnoreCase(type)) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
		}
	}

	@Autowired
	BRRS_GL_SCH_ReportService brrs_gl_sch_reportservice;

	@RequestMapping(value = "/GL_SCHupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_GL_SCH_ReportService.GL_SCH_Manual_Summary_Entity request) {

		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setREPORT_DATE(asondate);

			// call services
			brrs_gl_sch_reportservice.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@GetMapping("/downloadConsolidatedExcel")
	public void downloadConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadFile(filename, asondate, fromdate, todate, currency,
				type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}

	@GetMapping("/downloadADISBConsolidatedExcel")
	public void downloadADISBConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadADISBFile(filename, asondate, fromdate, todate, currency,
				type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}

	@GetMapping("/downloadBDISBConsolidatedExcel")
	public void downloadBDISBConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadBDISBFile(filename, asondate, fromdate, todate, currency,
				type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}

	@GetMapping("/downloadMDISBConsolidatedExcel")
	public void downloadMDISBConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadMDISBFile(filename, asondate, fromdate, todate, currency,
				type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}

	@GetMapping("/downloadUFCEConsolidatedExcel")
	public void downloadUFCEConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadUFCEFile(filename, asondate, fromdate, todate, currency,
				type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}

	@GetMapping("/downloadBGConsolidatedExcel")
	public void downloadBGConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadBGFile(filename, asondate, fromdate, todate, currency,
				type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}

	@Autowired
	BRRS_M_SIR_ReportService BRRS_M_SIR_ReportService;

	@RequestMapping(value = "/MSIRupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_SIR_Summary_Entity request1,

			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			// MAKER gate — MAN/ADMIN allowed as dual-role
			if (!isMaker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker (or MAN/ADMIN) can submit M_SIR modifications. Current role: " + role);
			}

			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("Came to M_SIR MAKER controller — date=" + asondate + ", role=" + role);

			request1.setReportDate(asondate);

			// ⚠️ Writes ONLY to BRRS_M_SIR_MOD_SUMMARYTABLE.
			// Live tables remain unchanged until Checker approval.
			BRRS_M_SIR_ReportService.updateReport(request1);

			return ResponseEntity.ok("Modification saved. Pending Checker verification.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/approveM_SIR", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> approveM_SIR(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can approve M_SIR. Current role: " + role);
			}

			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			System.out.println("Came to approveM_SIR (CHECKER) for date: " + asondate + ", role=" + role);

			// Reads BRRS_M_SIR_MOD_SUMMARYTABLE WHERE MODIFY_FLG='Y',
			// copies MOD → LIVE Summary + Detail, sets MODIFY_FLG='N'
			BRRS_M_SIR_ReportService.approveReport(asondate);

			return ResponseEntity.ok("Approved successfully — MOD values transferred to live tables.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Approval Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/verifyAuditM_SIR", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditM_SIR(

			@RequestParam("auditId") Long auditId,

			HttpServletRequest req) {

		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify M_SIR. Current role: " + role);
			}

			System.out.println("Came to verifyAuditM_SIR (CHECKER) for auditId=" + auditId + ", role=" + role);

			// Dispatches to AuditService.transferMSirData(auditRecord)
			// — see AuditService change: `else if (upperTable.contains("M_SIR"))`
			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_SIR_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_SIR_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			if (asondate != null) {

				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			BRRS_M_SIR_ReportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_Q_STAFF_Report_Service QSTAFF_service;

	@RequestMapping(value = "/Q_STAFFupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute Q_STAFF_Summary_Entity request1) {

		try {
			System.out.println("Came to single controller");

			if (asondate != null) {
				request1.setReport_date(asondate);
			}

			QSTAFF_service.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateQ_STAFF_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_Q_STAFF_Report_Service.Q_STAFF_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			QSTAFF_service.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_M_FXR_ReportService M_FXR_service;

	@RequestMapping(value = "/FXRupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_FXR_Summary_Entity request1) {

		try {
			System.out.println("Came to single controller");

			request1.setReportDate(asondate);

			M_FXR_service.updateReport1(request1);
			M_FXR_service.updateReport2(request1);
			M_FXR_service.updateReport3(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateM_FXR_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute M_FXR_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			if (asondate != null) {

				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReportDate());
			}

			M_FXR_service.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/AIDPupdateAll1", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAIDPReports(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@RequestParam("reportType") String reportType,

			@ModelAttribute BRRS_M_AIDP_ReportService.M_AIDP_Archival_Summary_Entity1 request1,
			@ModelAttribute BRRS_M_AIDP_ReportService.M_AIDP_Archival_Summary_Entity2 request2,
			@ModelAttribute BRRS_M_AIDP_ReportService.M_AIDP_Archival_Summary_Entity3 request3,
			@ModelAttribute BRRS_M_AIDP_ReportService.M_AIDP_Archival_Summary_Entity4 request4) {

		try {

			// ===== NORMAL FLOW =====
			request1.setReport_date(asondate);
			request2.setReport_date(asondate);
			request3.setReport_date(asondate);
			request4.setReport_date(asondate);

			// ===== SERVICE CALLS (RESUB) =====
			BigDecimal newVersion = AIDPreportService.updateResubReports(request1, request2, request3, request4);

			return ResponseEntity.ok()
					.header("X-New-Version", newVersion != null ? newVersion.toPlainString() : "")
					.body("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/SRWA12DupdateAll1", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports1(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam("reportType") String reportType,
			@ModelAttribute BRRS_M_SRWA_12D_ReportService.M_SRWA_12D_Resub_Summary_Entity request1) {

		try {
			System.out.println("Entered Controller");
			request1.setReport_date(asondate);

			// ✅ Create entities using the service instance
			BRRS_M_SRWA_12D_ReportService.M_SRWA_12D_Resub_Detail_Entity request2 = SRWA12DreportService.new M_SRWA_12D_Resub_Detail_Entity();

			BRRS_M_SRWA_12D_ReportService.M_SRWA_12D_Archival_Summary_Entity request3 = SRWA12DreportService.new M_SRWA_12D_Archival_Summary_Entity();

			BRRS_M_SRWA_12D_ReportService.M_SRWA_12D_Archival_Detail_Entity request4 = SRWA12DreportService.new M_SRWA_12D_Archival_Detail_Entity();

			// 🔹 Copy all values from request1 into other entities
			BeanUtils.copyProperties(request1, request2);
			BeanUtils.copyProperties(request1, request3);
			BeanUtils.copyProperties(request1, request4);

			// 🔹 Call service methods
			SRWA12DreportService.updateReport1(request1);
			SRWA12DreportService.updateReport2(request2);
			SRWA12DreportService.updateReport3(request3);
			SRWA12DreportService.updateReport4(request4);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_AS_11_ReportService BRRS_AS_11_ReportService;

	@RequestMapping(value = "/AS_11updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute AS_11_Summary_Entity1 request) {

		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setREPORT_DATE(asondate);

			// call services
			BRRS_AS_11_ReportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "downloadPdf", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<ByteArrayResource> downloadPdf(@RequestParam("reportid") String reportid,
			@RequestParam("asondate") String asondate, @RequestParam("fromdate") String fromdate,
			@RequestParam("todate") String todate, @RequestParam("currency") String currency,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String versionBD,
			@RequestParam(value = "subreportid", required = false) String subreportid,
			@RequestParam(value = "secid", required = false) String secid,
			@RequestParam(value = "dtltype", required = false) String dtltype,
			@RequestParam(value = "filename", required = false) String filename) {

		try {

			BigDecimal version = null;

			// SAFE VERSION CHECK (IMPORTANT)
			if (versionBD != null && !versionBD.trim().isEmpty() && !"null".equalsIgnoreCase(versionBD)
					&& !"undefined".equalsIgnoreCase(versionBD)) {

				version = new BigDecimal(versionBD.trim());
			}

			asondate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(asondate));

			fromdate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(fromdate));

			todate = dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(todate));

			byte[] pdfData = regreportServices.getPdfDownloadFile(reportid, filename, asondate, fromdate, todate,
					currency, subreportid, secid, dtltype, type, version);

			if (pdfData == null || pdfData.length == 0) {
				return ResponseEntity.noContent().build();
			}

			ByteArrayResource resource = new ByteArrayResource(pdfData);

			HttpHeaders headers = new HttpHeaders();
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename + ".pdf");

			return ResponseEntity.ok().headers(headers).contentLength(pdfData.length)
					.contentType(MediaType.APPLICATION_PDF).body(resource);

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	// Q_LARADV
		// Add screen navigating

		// CONTROLLER METHOD FOR ADD SCREEN

		@RequestMapping(value = "/BRRS_Q_LARADV/add", method = RequestMethod.GET)
		public ModelAndView addScreen(@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
				@RequestParam(value = "type", required = false) String type,
				@RequestParam(value = "version", required = false) BigDecimal version) {

			ModelAndView mv = new ModelAndView();
			mv.setViewName("BRRS/Q_LARADV");
			mv.addObject("displaymode", "add");
			mv.addObject("type", type);

			Q_LARADV_Summary_Entity entity = new Q_LARADV_Summary_Entity();
			entity.setReportDate(asondate);
			entity.setReportVersion(version);

			mv.addObject("qLaradv", entity);
			return mv;
		}

		@PostMapping("/saveBRRSQlaradv")
		@ResponseBody
		public ResponseEntity<String> saveBRRSQlaradv(@ModelAttribute Q_LARADV_Summary_Entity entity,
				@RequestParam(value = "type", required = false) String type) {
			try {
				BRRS_Q_LARADV_reportservice.saveQlaradv(entity, type);

				String msg = "RESUB".equalsIgnoreCase(type) ? "Resubmission Added Successfully"
						: "Record Saved Successfully";

				return ResponseEntity.ok(msg);
			} catch (Exception e) {
				e.printStackTrace();
				return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Save Failed : " + e.getMessage());
			}
		}

		@GetMapping("/BRRS_Q_LARADV/modify/{sno}")
		public String modifyQlaradv(@PathVariable Long sno, @RequestParam(value = "type", required = false) String type,
				Model model) {

			Q_LARADV_Summary_Entity entity = "RESUB".equalsIgnoreCase(type) ? BRRS_Q_LARADV_reportservice.findResubById(sno)
					: BRRS_Q_LARADV_reportservice.findById(sno);

			if (entity == null) {
				throw new RuntimeException("Record not found for SNO " + sno + " (type=" + type + ")");
			}

			model.addAttribute("qLaradv", entity);
			model.addAttribute("type", type);
			model.addAttribute("displaymode", "modify");
			return "BRRS/Q_LARADV";
		}

		@PostMapping("/updateBRRSQlaradv")
		@ResponseBody
		public ResponseEntity<String> updateBRRSQlaradv(@ModelAttribute Q_LARADV_Summary_Entity entity,
				@RequestParam(value = "type", required = false) String type) {
			try {
				BRRS_Q_LARADV_reportservice.updateQlaradv(entity, type);

				String msg = "RESUB".equalsIgnoreCase(type) ? "Resubmission Updated Successfully"
						: "Record Updated Successfully";

				return ResponseEntity.ok(msg);

			} catch (Exception e) {
				e.printStackTrace();
				return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + e.getMessage());
			}
		}

//		@PostMapping("/saveBRRSQlaradv") // keep your existing mapping path
//		@ResponseBody
//		public ResponseEntity<String> saveBRRSQlaradv(@ModelAttribute Q_LARADV_Summary_Entity entity,
//				@RequestParam(value = "type", required = false) String type) {
//			try {
//				BRRS_Q_LARADV_reportservice.saveQlaradv(entity, type);
	//
//				String msg = "RESUB".equalsIgnoreCase(type) ? "Resubmission Added Successfully"
//						: "Record Added Successfully";
	//
//				return ResponseEntity.ok(msg);
	//
//			} catch (Exception e) {
//				e.printStackTrace();
//				return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Save Failed : " + e.getMessage());
//			}
//		}

	@RequestMapping(value = "Rate/updateExchangeRate", method = RequestMethod.POST)
	@ResponseBody
	public String updateExchangeRate(
			@RequestParam(value = "currency", required = false, defaultValue = "INR") String currency,
			@RequestParam("rate") BigDecimal rate, @RequestParam("reportDate") String reportDate) {
		return regreportServices.updateExchangeRate(currency, rate, reportDate);
	}

	@RequestMapping(value = "Rate/getExchangeRate", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<Map<String, Object>> getExchangeRate(
			@RequestParam(value = "currency", required = false, defaultValue = "INR") String currency,
			@RequestParam(value = "reportDate", required = false) String reportDate) {
		try {
			Map<String, Object> details = regreportServices.getExchangeRateDetails(currency, reportDate);
			return ResponseEntity.ok(details);
		} catch (Exception e) {
			return ResponseEntity.ok(Collections.emptyMap());
		}
	}

	@RequestMapping(value = "Rate/getAllExchangeRates", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<List<Map<String, Object>>> getAllExchangeRates() {
		try {
			List<Map<String, Object>> list = regreportServices.getAllExchangeRates();
			return ResponseEntity.ok(list);
		} catch (Exception e) {
			return ResponseEntity.ok(Collections.emptyList());
		}
	}

	@Autowired
	private Exceltopdfservice exceltopdfservice;

	@Autowired
	private BRRS_IRRBB_BORROWINGS_ReportService BRRS_IRRBB_BORROWINGS_reportService;

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — ADD FORM
	// URL: GET /Reports/IRRBB_BORROWINGS/add
	// ─────────────────────────────────────────────────────────────────────────
	@GetMapping("IRRBB_BORROWINGS/add")
	public ModelAndView showIRRBB_BORROWINGSAddPage(
			@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
			@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
			@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
			HttpServletRequest req) {

		String userId = (String) req.getSession().getAttribute("USERID");
		logger.info("IRRBB_BORROWINGS add page by user={}", userId);

		ModelAndView mv = new ModelAndView("BRRS/IRRBB_BORROWINGS");
		mv.addObject("displaymode", "add");
		mv.addObject("irrbbBorrowings", new BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity());
		mv.addObject("reportid", "IRRBB_BORROWINGS");
		mv.addObject("asondate", asondate);
		mv.addObject("fromdate", fromdate);
		mv.addObject("todate", todate);
		return mv;
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — SAVE NEW SUMMARY RECORD
	// URL: POST /Reports/IRRBB_BORROWINGS/save
	// ─────────────────────────────────────────────────────────────────────────
	@PostMapping("IRRBB_BORROWINGS/save")
	public String saveIRRBB_BORROWINGSRecord(
			@ModelAttribute("irrbbBorrowings") BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity entity,
			@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
			@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
			@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
			HttpServletRequest req) {

		String userId = (String) req.getSession().getAttribute("USERID");
		logger.info("IRRBB_BORROWINGS save new record by user={}", userId);

		BRRS_IRRBB_BORROWINGS_reportService.saveRecord(entity);

		return "redirect:/Reports/IRRBB_BORROWINGS/add" + "?asondate=" + asondate + "&fromdate=" + fromdate + "&todate="
				+ todate;
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — MODIFY FORM
	// URL: GET /Reports/IRRBB_BORROWINGS/modify/{id}
	// ─────────────────────────────────────────────────────────────────────────
	@GetMapping("IRRBB_BORROWINGS/modify/{id}")
	public ModelAndView showIRRBB_BORROWINGSModifyPage(@PathVariable("id") Long id,
			@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
			@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
			@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
			HttpServletRequest req) {

		String userId = (String) req.getSession().getAttribute("USERID");
		logger.info("IRRBB_BORROWINGS modify page - id={} by user={}", id, userId);

		BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity entity = BRRS_IRRBB_BORROWINGS_reportService
				.findById(id);

		ModelAndView mv = new ModelAndView("BRRS/IRRBB_BORROWINGS");
		mv.addObject("displaymode", "modify");
		mv.addObject("irrbbBorrowings", entity);
		mv.addObject("reportid", "IRRBB_BORROWINGS");
		mv.addObject("asondate", asondate);
		mv.addObject("fromdate", fromdate);
		mv.addObject("todate", todate);
		return mv;
	}

	// ─────────────────────────────────────────────────────────────────────────
		// IRRBB_BORROWINGS — UPDATE SUMMARY RECORD
		// URL: POST /Reports/IRRBB_BORROWINGS/update
		// ─────────────────────────────────────────────────────────────────────────
		@PostMapping("IRRBB_BORROWINGS/update")
		public String updateIRRBB_BORROWINGSRecord(
				@ModelAttribute("irrbbBorrowings") BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity entity,
				@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
				@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
				@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
				RedirectAttributes redirectAttributes, HttpServletRequest req) {

			String userId = (String) req.getSession().getAttribute("USERID");
			logger.info("IRRBB_BORROWINGS update - sno={} date={} by user={}", entity.getSno(), entity.getReportDate(),
					userId);

			try {
				BRRS_IRRBB_BORROWINGS_reportService.updateRecord(entity);

				String formattedAson = formatDateForRedirect(asondate);
				String formattedFrom = formatDateForRedirect(fromdate);
				String formattedTo = formatDateForRedirect(todate);

				redirectAttributes.addFlashAttribute("successMessage", "Modification saved. Pending Checker verification.");
				redirectAttributes.addFlashAttribute("successType", "success");

				return "redirect:/Reports/IRRBB_BORROWINGS" + "?asondate=" + formattedAson + "&fromdate=" + formattedFrom
						+ "&todate=" + formattedTo + "&dtltype=report";
			} catch (Exception e) {
				logger.error("Error staging IRRBB_BORROWINGS modification", e);
				redirectAttributes.addFlashAttribute("successMessage", "❌ Failed to save modification: " + e.getMessage());
				redirectAttributes.addFlashAttribute("successType", "error");

				// Preserve asondate so the modify page can reload the pending MOD record
				return "redirect:/Reports/IRRBB_BORROWINGS/modify/" + entity.getSno() + "?asondate=" + asondate
						+ "&fromdate=" + fromdate + "&todate=" + todate;
			}
		}



	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DETAIL VIEW
	// URL: GET /Reports/IRRBB_BORROWINGS/detail
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/detail", method = RequestMethod.GET)
	public ModelAndView irrbbBorrowingsDetail(@RequestParam String fromdate, @RequestParam String todate,
			@RequestParam(defaultValue = "") String asondate) {
		return BRRS_IRRBB_BORROWINGS_reportService.getIRRBB_BORROWINGS_DetailView(fromdate, todate, todate);
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DETAIL SAVE
	// URL: POST /Reports/IRRBB_BORROWINGS/detail/save
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/detail/save", method = RequestMethod.POST)
	public ModelAndView irrbbBorrowingsDetailSave(
			@ModelAttribute("irrbbBorrowings") BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity entity,
			@RequestParam String asondate, @RequestParam String fromdate, @RequestParam String todate) {
		BRRS_IRRBB_BORROWINGS_reportService.saveDetailRecord(entity);
		return BRRS_IRRBB_BORROWINGS_reportService.getIRRBB_BORROWINGS_DetailView(fromdate, todate, asondate);
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DETAIL MODIFY FORM
	// URL: GET /Reports/IRRBB_BORROWINGS/detail/modify/{id}
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/detail/modify/{id}", method = RequestMethod.GET)
	public ModelAndView irrbbBorrowingsDetailModifyForm(@PathVariable Long id, @RequestParam String asondate,
			@RequestParam String fromdate, @RequestParam String todate) {
		BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity entity = BRRS_IRRBB_BORROWINGS_reportService
				.findDetailById(id);
		ModelAndView mv = new ModelAndView("BRRS/IRRBB_BORROWINGS");
		mv.addObject("irrbbBorrowings", entity);
		mv.addObject("displaymode", "detail-modify");
		mv.addObject("asondate", asondate);
		mv.addObject("fromdate", fromdate);
		mv.addObject("todate", todate);
		return mv;
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DETAIL UPDATE
	// URL: POST /Reports/IRRBB_BORROWINGS/detail/update
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/detail/update", method = RequestMethod.POST)
	public ModelAndView irrbbBorrowingsDetailUpdate(
			@ModelAttribute("irrbbBorrowings") BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity entity,
			@RequestParam String asondate, @RequestParam String fromdate, @RequestParam String todate) {
		BRRS_IRRBB_BORROWINGS_reportService.updateDetailRecord(entity);
		return BRRS_IRRBB_BORROWINGS_reportService.getIRRBB_BORROWINGS_DetailView(fromdate, todate, asondate);
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DOWNLOAD SUMMARY EXCEL
	// URL: GET /Reports/IRRBB_BORROWINGS/downloadSummary
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/downloadSummary", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<ByteArrayResource> downloadIrrbbBorrowingsSummary(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {
		response.setContentType("application/octet-stream");
		try {
			byte[] data;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_BORROWINGS_reportService.generateArchiveSummaryExcel(todate);
				filename = "IRRBB_BORROWINGS_Archive_Summary.xlsx";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_BORROWINGS_reportService.generateResubSummaryExcel(todate);
				filename = "IRRBB_BORROWINGS_Resub_Summary.xlsx";
			} else {
				data = BRRS_IRRBB_BORROWINGS_reportService.generateSummaryExcel(todate);
				filename = "IRRBB_BORROWINGS_Summary.xlsx";
			}
			if (data == null || data.length == 0)
				return ResponseEntity.noContent().build();
			HttpHeaders headers = new HttpHeaders();
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
			return ResponseEntity.ok().headers(headers).contentLength(data.length)
					.contentType(MediaType
							.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
					.body(new ByteArrayResource(data));
		} catch (Exception e) {
			logger.error("IRRBB_BORROWINGS downloadSummary ERROR", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DOWNLOAD DETAIL EXCEL
	// URL: GET /Reports/IRRBB_BORROWINGS/downloadDetail
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/downloadDetail", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<ByteArrayResource> downloadIrrbbBorrowingsDetail(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {
		response.setContentType("application/octet-stream");
		try {
			byte[] data;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_BORROWINGS_reportService.generateArchiveDetailExcel(todate);
				filename = "IRRBB_BORROWINGS_Archive_Detail.xlsx";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_BORROWINGS_reportService.generateResubDetailExcel(todate);
				filename = "IRRBB_BORROWINGS_Resub_Detail.xlsx";
			} else {
				data = BRRS_IRRBB_BORROWINGS_reportService.generateDetailExcel(todate);
				filename = "IRRBB_BORROWINGS_Detail.xlsx";
			}
			if (data == null || data.length == 0)
				return ResponseEntity.noContent().build();
			HttpHeaders headers = new HttpHeaders();
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
			return ResponseEntity.ok().headers(headers).contentLength(data.length)
					.contentType(MediaType
							.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
					.body(new ByteArrayResource(data));
		} catch (Exception e) {
			logger.error("IRRBB_BORROWINGS downloadDetail ERROR", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DOWNLOAD SUMMARY PDF
	// URL: GET /Reports/IRRBB_BORROWINGS/downloadSummaryPdf
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/downloadSummaryPdf", method = RequestMethod.GET)
	public void downloadIrrbbBorrowingsSummaryPdf(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {
		try {
			byte[] excelBytes;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_BORROWINGS_reportService.generateArchiveSummaryExcel(todate);
				filename = "IRRBB_BORROWINGS_Archive_Summary.pdf";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_BORROWINGS_reportService.generateResubSummaryExcel(todate);
				filename = "IRRBB_BORROWINGS_Resub_Summary.pdf";
			} else {
				excelBytes = BRRS_IRRBB_BORROWINGS_reportService.generateSummaryExcel(todate);
				filename = "IRRBB_BORROWINGS_Summary.pdf";
			}
			byte[] pdfBytes = exceltopdfservice.convertExcelBytesToPdf(excelBytes);
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
			response.setContentLength(pdfBytes.length);
			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}
		} catch (Exception e) {
			logger.error("IRRBB_BORROWINGS downloadSummaryPdf ERROR", e);
			response.setStatus(500);
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — DOWNLOAD DETAIL PDF
	// URL: GET /Reports/IRRBB_BORROWINGS/downloadDetailPdf
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_BORROWINGS/downloadDetailPdf", method = RequestMethod.GET)
	public void downloadIrrbbBorrowingsDetailPdf(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {
		try {
			byte[] excelBytes;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_BORROWINGS_reportService.generateArchiveDetailExcel(todate);
				filename = "IRRBB_BORROWINGS_Archive_Detail.pdf";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_BORROWINGS_reportService.generateResubDetailExcel(todate);
				filename = "IRRBB_BORROWINGS_Resub_Detail.pdf";
			} else {
				excelBytes = BRRS_IRRBB_BORROWINGS_reportService.generateDetailExcel(todate);
				filename = "IRRBB_BORROWINGS_Detail.pdf";
			}
			byte[] pdfBytes = exceltopdfservice.convertExcelBytesToPdf(excelBytes);
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
			response.setContentLength(pdfBytes.length);
			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}
		} catch (Exception e) {
			logger.error("IRRBB_BORROWINGS downloadDetailPdf ERROR", e);
			response.setStatus(500);
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_BORROWINGS — RESUBMISSION (M_OB pattern: inserts new versioned row)
	// URL: POST /Reports/UpdateIRRBB_BORROWINGS_ReSub
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "/UpdateIRRBB_BORROWINGS_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateIRRBBBorrowingsReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_IRRBB_BORROWINGS_ReportService.IRRBB_BORROWINGS_Summary_Entity request,
			HttpServletRequest req) {
		try {
			System.out.println("Came to IRRBB_BORROWINGS Resub Controller");
			if (asondate != null) {
				request.setReportDate(asondate);
				System.out.println("Set Report Date: " + asondate);
			}
			BRRS_IRRBB_BORROWINGS_reportService.updateResubRecord(request);
			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BRRS_IRRBB_PLACEMENTS_ReportService BRRS_IRRBB_PLACEMENTS_reportservice;

	// ============================================================
	// Helper: safely format a date string for use in a redirect URL.
	// Accepts "dd/MM/yyyy" (raw form input) or already-formatted
	// "dd-MMM-yyyy" values, and always returns dd-MMM-yyyy (or "" if blank).
	// ============================================================
	private String formatDateForRedirect(String dateStr) {
		if (dateStr == null || dateStr.trim().isEmpty()) {
			return "";
		}
		try {
			// Case 1: incoming value is dd/MM/yyyy -> reformat to dd-MMM-yyyy
			return dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(dateStr));
		} catch (ParseException e1) {
			try {
				// Case 2: already dd-MMM-yyyy -> just validate and pass through
				dateFormat.parse(dateStr);
				return dateStr;
			} catch (ParseException e2) {
				// Case 3: unrecognized format -> don't fail the redirect, just pass through raw
				logger.warn("formatDateForRedirect: unable to parse date '{}', returning as-is", dateStr);
				return dateStr;
			}
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — ADD FORM
	// URL: GET /Reports/IRRBB_PLACEMENTS/add
	// ─────────────────────────────────────────────────────────────────────────
	@GetMapping("IRRBB_PLACEMENTS/add")
	public ModelAndView showIRRBB_PLACEMENTSAddPage(
			@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
			@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
			@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
			HttpServletRequest req) {

		String userId = (String) req.getSession().getAttribute("USERID");
		logger.info("IRRBB_PLACEMENTS add page by user={}", userId);

		ModelAndView mv = new ModelAndView("BRRS/IRRBB_PLACEMENTS");
		mv.addObject("displaymode", "add");
		mv.addObject("irrbbPlacements", new BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity());
		mv.addObject("reportid", "IRRBB_PLACEMENTS");
		mv.addObject("asondate", asondate);
		mv.addObject("fromdate", fromdate);
		mv.addObject("todate", todate);

		// ✅ NEW — visible-role + safe defaults so header buttons render on Add screen
		String role = userId != null ? userProfileRep.getUserRole(userId) : null;
		mv.addObject("role", role);
		mv.addObject("archiveMode", Boolean.FALSE);
		mv.addObject("resubMode", Boolean.FALSE);
		mv.addObject("currency", "PULA");
		logger.info("IRRBB_PLACEMENTS add page — role={}", role);

		return mv;
	}

	// ============================================================
	// ✅ UPDATED SAVE METHOD WITH PROPER DATE FORMATTING
	// ============================================================
	@PostMapping("IRRBB_PLACEMENTS/save")
	public String saveIRRBB_PLACEMENTSRecord(
			@ModelAttribute("irrbbPlacements") BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity entity,
			@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
			@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
			@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
			RedirectAttributes redirectAttributes, HttpServletRequest req) {

		String userId = (String) req.getSession().getAttribute("USERID");
		logger.info("IRRBB_PLACEMENTS save new record by user={}", userId);

		try {
			BRRS_IRRBB_PLACEMENTS_reportservice.saveRecord(entity);

			// Format dates for redirect
			String formattedAson = formatDateForRedirect(asondate);
			String formattedFrom = formatDateForRedirect(fromdate);
			String formattedTo = formatDateForRedirect(todate);

			redirectAttributes.addFlashAttribute("successMessage", "✅ Record saved successfully!");
			redirectAttributes.addFlashAttribute("successType", "success");

			return "redirect:/Reports/IRRBB_PLACEMENTS" + "?asondate=" + formattedAson + "&fromdate=" + formattedFrom
					+ "&todate=" + formattedTo + "&dtltype=report";
		} catch (Exception e) {
			logger.error("Error saving IRRBB_PLACEMENTS record", e);
			redirectAttributes.addFlashAttribute("successMessage", "❌ Failed to save record: " + e.getMessage());
			redirectAttributes.addFlashAttribute("successType", "error");

			return "redirect:/Reports/IRRBB_PLACEMENTS/add" + "?asondate=" + asondate + "&fromdate=" + fromdate
					+ "&todate=" + todate;
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — MODIFY FORM
	// URL: GET /Reports/IRRBB_PLACEMENTS/modify/{id}
	// ─────────────────────────────────────────────────────────────────────────
	@GetMapping("IRRBB_PLACEMENTS/modify/{id}")
	public ModelAndView showIRRBB_PLACEMENTSModifyPage(@PathVariable("id") Long id,
			@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
			@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
			@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
			HttpServletRequest req) {

		String userId = (String) req.getSession().getAttribute("USERID");
		logger.info("IRRBB_PLACEMENTS modify page - id={} by user={}", id, userId);

		// 1) Load LIVE row as the fallback
		BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity entity = BRRS_IRRBB_PLACEMENTS_reportservice
				.findById(id);

		// 2) Prefer a pending MOD row so the Maker continues editing their own staged
		// values
		if (entity != null && entity.getReportDate() != null) {
			BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity mod = BRRS_IRRBB_PLACEMENTS_reportservice
					.findModRecordByReportDate(entity.getReportDate());
			if (mod != null) {
				mod.setSno(entity.getSno());
				entity = mod;
				logger.info("IRRBB_PLACEMENTS modify page — using pending MOD record for date={}",
						entity.getReportDate());
			}
		}

		ModelAndView mv = new ModelAndView("BRRS/IRRBB_PLACEMENTS");
		mv.addObject("displaymode", "modify");
		mv.addObject("irrbbPlacements", entity);
		mv.addObject("reportid", "IRRBB_PLACEMENTS");
		mv.addObject("asondate", asondate);
		mv.addObject("fromdate", fromdate);
		mv.addObject("todate", todate);

		// ✅ NEW — same safety net as the Add screen
		String role = userId != null ? userProfileRep.getUserRole(userId) : null;
		mv.addObject("role", role);
		mv.addObject("archiveMode", Boolean.FALSE);
		mv.addObject("resubMode", Boolean.FALSE);
		mv.addObject("currency", "PULA");
		logger.info("IRRBB_PLACEMENTS modify page — role={}", role);

		return mv;
	}

	// ============================================================
	// ✅ UPDATED UPDATE METHOD WITH PROPER DATE FORMATTING
	// ============================================================
	@PostMapping("IRRBB_PLACEMENTS/update")
	public String updateIRRBB_PLACEMENTSRecord(
			@ModelAttribute("irrbbPlacements") BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity entity,
			@RequestParam(value = "asondate", required = false, defaultValue = "") String asondate,
			@RequestParam(value = "fromdate", required = false, defaultValue = "") String fromdate,
			@RequestParam(value = "todate", required = false, defaultValue = "") String todate,
			RedirectAttributes redirectAttributes, HttpServletRequest req) {

		String userId = (String) req.getSession().getAttribute("USERID");
		logger.info("IRRBB_PLACEMENTS update - sno={} date={} by user={}", entity.getSno(), entity.getReportDate(),
				userId);

		try {
			BRRS_IRRBB_PLACEMENTS_reportservice.updateRecord(entity);

			String formattedAson = formatDateForRedirect(asondate);
			String formattedFrom = formatDateForRedirect(fromdate);
			String formattedTo = formatDateForRedirect(todate);

			redirectAttributes.addFlashAttribute("successMessage", "Modification saved. Pending Checker verification.");
			redirectAttributes.addFlashAttribute("successType", "success");

			return "redirect:/Reports/IRRBB_PLACEMENTS" + "?asondate=" + formattedAson + "&fromdate=" + formattedFrom
					+ "&todate=" + formattedTo + "&dtltype=report";
		} catch (Exception e) {
			logger.error("Error staging IRRBB_PLACEMENTS modification", e);
			redirectAttributes.addFlashAttribute("successMessage", "❌ Failed to save modification: " + e.getMessage());
			redirectAttributes.addFlashAttribute("successType", "error");

			// Preserve asondate so the modify page can reload the pending MOD record (FIX
			// #7)
			return "redirect:/Reports/IRRBB_PLACEMENTS/modify/" + entity.getSno() + "?asondate=" + asondate
					+ "&fromdate=" + fromdate + "&todate=" + todate;
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DETAIL VIEW
	// URL: GET /Reports/IRRBB_PLACEMENTS/detail
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/detail", method = RequestMethod.GET)
	public ModelAndView irrbbPlacementsDetail(@RequestParam String fromdate, @RequestParam String todate,
			@RequestParam(defaultValue = "") String asondate) {
		return BRRS_IRRBB_PLACEMENTS_reportservice.getIRRBB_PLACEMENTS_DetailView(fromdate, todate, asondate);
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DETAIL SAVE
	// URL: POST /Reports/IRRBB_PLACEMENTS/detail/save
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/detail/save", method = RequestMethod.POST)
	public ModelAndView irrbbPlacementsDetailSave(
			@ModelAttribute("irrbbPlacements") BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity entity,
			@RequestParam String asondate, @RequestParam String fromdate, @RequestParam String todate,
			RedirectAttributes redirectAttributes) { // ✅ ADD THIS PARAMETER

		try {
			BRRS_IRRBB_PLACEMENTS_reportservice.saveDetailRecord(entity);
			// ✅ ADD SUCCESS MESSAGE
			redirectAttributes.addFlashAttribute("successMessage", "✅ Detail record saved successfully!");
			redirectAttributes.addFlashAttribute("successType", "success");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("successMessage", "❌ Failed to save detail record: " + e.getMessage());
			redirectAttributes.addFlashAttribute("successType", "error");
		}

		return BRRS_IRRBB_PLACEMENTS_reportservice.getIRRBB_PLACEMENTS_DetailView(fromdate, todate, asondate);
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DETAIL MODIFY FORM
	// URL: GET /Reports/IRRBB_PLACEMENTS/detail/modify/{id}
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/detail/modify/{id}", method = RequestMethod.GET)
	public ModelAndView irrbbPlacementsDetailModifyForm(@PathVariable Long id, @RequestParam String asondate,
			@RequestParam String fromdate, @RequestParam String todate, HttpServletRequest req) {

		BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity entity = BRRS_IRRBB_PLACEMENTS_reportservice
				.findDetailById(id);

		ModelAndView mv = new ModelAndView("BRRS/IRRBB_PLACEMENTS");
		mv.addObject("irrbbPlacements", entity);
		mv.addObject("displaymode", "detail-modify");
		mv.addObject("asondate", asondate);
		mv.addObject("fromdate", fromdate);
		mv.addObject("todate", todate);

		// ✅ NEW — role + defaults so Detail-Modify header also renders buttons
		String userId = (String) req.getSession().getAttribute("USERID");
		String role = userId != null ? userProfileRep.getUserRole(userId) : null;
		mv.addObject("role", role);
		mv.addObject("archiveMode", Boolean.FALSE);
		mv.addObject("resubMode", Boolean.FALSE);
		mv.addObject("reportid", "IRRBB_PLACEMENTS");
		mv.addObject("currency", "PULA");
		logger.info("IRRBB_PLACEMENTS detail-modify — role={}", role);

		return mv;
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DETAIL UPDATE
	// URL: POST /Reports/IRRBB_PLACEMENTS/detail/update
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/detail/update", method = RequestMethod.POST)
	public ModelAndView irrbbPlacementsDetailUpdate(
			@ModelAttribute("irrbbPlacements") BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity entity,
			@RequestParam String asondate, @RequestParam String fromdate, @RequestParam String todate,
			RedirectAttributes redirectAttributes) { // ✅ ADD THIS PARAMETER

		try {
			BRRS_IRRBB_PLACEMENTS_reportservice.updateDetailRecord(entity);
			// ✅ ADD SUCCESS MESSAGE
			redirectAttributes.addFlashAttribute("successMessage", "✅ Detail record updated successfully!");
			redirectAttributes.addFlashAttribute("successType", "success");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("successMessage",
					"❌ Failed to update detail record: " + e.getMessage());
			redirectAttributes.addFlashAttribute("successType", "error");
		}

		return BRRS_IRRBB_PLACEMENTS_reportservice.getIRRBB_PLACEMENTS_DetailView(fromdate, todate, asondate);
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DOWNLOAD SUMMARY EXCEL
	// URL: GET /Reports/IRRBB_PLACEMENTS/downloadSummary
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/downloadSummary", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<ByteArrayResource> downloadIrrbbPlacementsSummary(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {

		if (todate == null || todate.trim().isEmpty()) {
			return ResponseEntity.badRequest().build();
		}
		response.setContentType("application/octet-stream");
		try {
			byte[] data;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_PLACEMENTS_reportservice.generateArchiveSummaryExcel(todate);
				filename = "IRRBB_PLACEMENTS_Archive_Summary.xlsx";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_PLACEMENTS_reportservice.generateResubSummaryExcel(todate);
				filename = "IRRBB_PLACEMENTS_Resub_Summary.xlsx";
			} else {
				data = BRRS_IRRBB_PLACEMENTS_reportservice.generateSummaryExcel(todate);
				filename = "IRRBB_PLACEMENTS_Summary.xlsx";
			}
			if (data == null || data.length == 0)
				return ResponseEntity.noContent().build();
			HttpHeaders headers = new HttpHeaders();
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
			return ResponseEntity.ok().headers(headers).contentLength(data.length)
					.contentType(MediaType
							.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
					.body(new ByteArrayResource(data));
		} catch (Exception e) {
			logger.error("IRRBB_PLACEMENTS downloadSummary ERROR", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DOWNLOAD DETAIL EXCEL
	// URL: GET /Reports/IRRBB_PLACEMENTS/downloadDetail
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/downloadDetail", method = RequestMethod.GET)
	@ResponseBody
	public ResponseEntity<ByteArrayResource> downloadIrrbbPlacementsDetail(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {

		if (todate == null || todate.trim().isEmpty()) {
			return ResponseEntity.badRequest().build();
		}
		response.setContentType("application/octet-stream");
		try {
			byte[] data;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_PLACEMENTS_reportservice.generateArchiveDetailExcel(todate);
				filename = "IRRBB_PLACEMENTS_Archive_Detail.xlsx";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				data = BRRS_IRRBB_PLACEMENTS_reportservice.generateResubDetailExcel(todate);
				filename = "IRRBB_PLACEMENTS_Resub_Detail.xlsx";
			} else {
				data = BRRS_IRRBB_PLACEMENTS_reportservice.generateDetailExcel(todate);
				filename = "IRRBB_PLACEMENTS_Detail.xlsx";
			}
			if (data == null || data.length == 0)
				return ResponseEntity.noContent().build();
			HttpHeaders headers = new HttpHeaders();
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename);
			return ResponseEntity.ok().headers(headers).contentLength(data.length)
					.contentType(MediaType
							.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
					.body(new ByteArrayResource(data));
		} catch (Exception e) {
			logger.error("IRRBB_PLACEMENTS downloadDetail ERROR", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DOWNLOAD SUMMARY PDF
	// URL: GET /Reports/IRRBB_PLACEMENTS/downloadSummaryPdf
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/downloadSummaryPdf", method = RequestMethod.GET)
	public void downloadIrrbbPlacementsSummaryPdf(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {
		if (todate == null || todate.trim().isEmpty()) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			return;
		}
		try {
			byte[] excelBytes;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_PLACEMENTS_reportservice.generateArchiveSummaryExcel(todate);
				filename = "IRRBB_PLACEMENTS_Archive_Summary.pdf";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_PLACEMENTS_reportservice.generateResubSummaryExcel(todate);
				filename = "IRRBB_PLACEMENTS_Resub_Summary.pdf";
			} else {
				excelBytes = BRRS_IRRBB_PLACEMENTS_reportservice.generateSummaryExcel(todate);
				filename = "IRRBB_PLACEMENTS_Summary.pdf";
			}
			if (excelBytes == null || excelBytes.length == 0) {
				response.setStatus(HttpServletResponse.SC_NO_CONTENT);
				return;
			}
			byte[] pdfBytes = exceltopdfservice.convertExcelBytesToPdf(excelBytes);
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
			response.setContentLength(pdfBytes.length);
			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}
		} catch (Exception e) {
			logger.error("IRRBB_PLACEMENTS downloadSummaryPdf ERROR", e);
			if (!response.isCommitted())
				response.reset();
			response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — DOWNLOAD DETAIL PDF
	// URL: GET /Reports/IRRBB_PLACEMENTS/downloadDetailPdf
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "IRRBB_PLACEMENTS/downloadDetailPdf", method = RequestMethod.GET)
	public void downloadIrrbbPlacementsDetailPdf(@RequestParam String todate,
			@RequestParam(required = false) String type, HttpServletResponse response) {
		if (todate == null || todate.trim().isEmpty()) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			return;
		}
		try {
			byte[] excelBytes;
			String filename;
			if ("ARCHIVAL".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_PLACEMENTS_reportservice.generateArchiveDetailExcel(todate);
				filename = "IRRBB_PLACEMENTS_Archive_Detail.pdf";
			} else if ("RESUB".equalsIgnoreCase(type)) {
				excelBytes = BRRS_IRRBB_PLACEMENTS_reportservice.generateResubDetailExcel(todate);
				filename = "IRRBB_PLACEMENTS_Resub_Detail.pdf";
			} else {
				excelBytes = BRRS_IRRBB_PLACEMENTS_reportservice.generateDetailExcel(todate);
				filename = "IRRBB_PLACEMENTS_Detail.pdf";
			}
			if (excelBytes == null || excelBytes.length == 0) {
				response.setStatus(HttpServletResponse.SC_NO_CONTENT);
				return;
			}
			byte[] pdfBytes = exceltopdfservice.convertExcelBytesToPdf(excelBytes);
			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
			response.setContentLength(pdfBytes.length);
			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}
		} catch (Exception e) {
			logger.error("IRRBB_PLACEMENTS downloadDetailPdf ERROR", e);
			if (!response.isCommitted())
				response.reset();
			response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
		}
	}

	// ─────────────────────────────────────────────────────────────────────────
	// IRRBB_PLACEMENTS — RESUBMISSION (inserts new versioned row)
	// URL: POST /Reports/UpdateIRRBB_PLACEMENTS_ReSub
	// ─────────────────────────────────────────────────────────────────────────
	@RequestMapping(value = "/UpdateIRRBB_PLACEMENTS_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateIRRBBPlacementsReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute BRRS_IRRBB_PLACEMENTS_ReportService.IRRBB_PLACEMENTS_Summary_Entity request,
			HttpServletRequest req) {
		try {
			System.out.println("Came to IRRBB_PLACEMENTS Resub Controller");

			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}
			request.setReportDate(asondate);
			System.out.println("Set Report Date: " + asondate);

			BRRS_IRRBB_PLACEMENTS_reportservice.updateResubRecord(request);
			return ResponseEntity.ok("Resubmission Updated Successfully");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_CASH_FLOW_ReportService BRRS_CASH_FLOW_ReportService;

	@PostMapping("/CASH_FLOWupdateAll")
	public ResponseEntity<String> updateReportS(
			@RequestParam("asondate") @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam("type") String type, HttpServletRequest request) {

		try {

			System.out.println("Came to single controller. Type : " + type + " Date : " + asondate);

			boolean isResub = "RESUB".equalsIgnoreCase(type);

			Object entityInstance = isResub
					? new BRRS_CASH_FLOW_ReportService.CASH_FLOW_Manual_Archival_Summary_Entity()
					: new BRRS_CASH_FLOW_ReportService.CASH_FLOW_Manual_Summary_Entity();

			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);

			binder.bind(request);

			// Set report date
			Method setDateMethod = entityInstance.getClass().getMethod("setREPORT_DATE", Date.class);

			setDateMethod.invoke(entityInstance, asondate);

			System.out.println("Entity Created : " + entityInstance.getClass().getSimpleName());

			BRRS_CASH_FLOW_ReportService.updateReport(entityInstance, type);

			if (isResub) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + root.getMessage());
		}
	}

	// BATCH UPDATE METHOD FOR INLINE CELL EDITS
	@RequestMapping(value = "/updateAllBRRSIrradv", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllBRRSIrradv(
			@RequestBody List<BRRS_IRRBB_ADVANCES_ReportService.IRRBB_ADVANCES_Update_Row> rows,
			@RequestParam(value = "type", required = false) String type) {
		try {
			BRRS_IRRBB_ADVANCES_reportservice.updateAllIrradvRows(rows, type);
			if ("RESUB".equalsIgnoreCase(type)) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}
			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// BATCH UPDATE METHOD FOR INLINE CELL EDITS (IRRBB_DEPOSITS)
	@RequestMapping(value = "/updateAllBRRSIrrdep", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllBRRSIrrdep(
			@RequestBody List<BRRS_IRRBB_DEPOSITS_ReportService.IRRBB_DEPOSITS_Update_Row> rows,
			@RequestParam(value = "type", required = false) String type, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userid != null ? userProfileRep.getUserRole(userid) : null;

			// Checkers verify; they must not submit modifications
			if (isCheckerOnly(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Checker cannot modify IRRBB_DEPOSITS. Current role: " + role);
			}

			// Resubmission data is not part of the Maker-Checker flow (unchanged behaviour)
			if ("RESUB".equalsIgnoreCase(type)) {
				BRRS_IRRBB_DEPOSITS_reportservice.updateAllIrrdepRows(rows, type);
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}

			// Maker: goes into BRRS_IRRBB_DEPOSITS_MOD_SUMMARYTABLE only; live tables untouched
			boolean submitted = BRRS_IRRBB_DEPOSITS_reportservice.submitIrrdepForChecker(rows);
			if (!submitted) {
				return ResponseEntity.ok("No changes were made.");
			}
			return ResponseEntity.ok("Modification saved. Pending Checker verification.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	// BATCH UPDATE METHOD FOR INLINE CELL EDITS (UFCE_ANNEXURE)
	@RequestMapping(value = "/updateAllBRRSUfceAnnexure", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllBRRSUfceAnnexure(
			@RequestBody List<BRRS_UFCE_ANNEXURE_ReportService.UFCE_ANNEXURE_Update_Row> rows,
			@RequestParam(value = "type", required = false) String type) {
		try {
			BRRS_UFCE_ANNEXURE_reportservice.updateAllUfceAnnexureRows(rows, type);
			if ("RESUB".equalsIgnoreCase(type)) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}
			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_DBS10_FINCON_II_1A_ReportService BRRS_DBS10_FINCON_II_1A_ReportService;

	@PostMapping("/DBS10_FINCON_II_1AupdateAll")
	public ResponseEntity<String> updateReportBG(
			@RequestParam("asondate") @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam("type") String type, HttpServletRequest request) {

		try {

			System.out.println("Came to single controller. Type : " + type + " Date : " + asondate);

			boolean isResub = "RESUB".equalsIgnoreCase(type);

			Object entityInstance = isResub
					? new BRRS_DBS10_FINCON_II_1A_ReportService.DBS10_FINCON_II_1A_Manual_Archival_Summary_Entity()
					: new BRRS_DBS10_FINCON_II_1A_ReportService.DBS10_FINCON_II_1A_Manual_Summary_Entity();

			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);

			binder.bind(request);

			// Set report date
			Method setDateMethod = entityInstance.getClass().getMethod("setREPORT_DATE", Date.class);

			setDateMethod.invoke(entityInstance, asondate);

			System.out.println("Entity Created : " + entityInstance.getClass().getSimpleName());

			BRRS_DBS10_FINCON_II_1A_ReportService.updateReport(entityInstance, type);

			if (isResub) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {

			e.printStackTrace();

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + root.getMessage());
		}
	}

	@Autowired
	BRRS_FORMAT_NEW_CPR_ReportService BRRS_FORMAT_NEW_CPR_ReportService;

	private static boolean isCheckerOnly(String role) {
		if (role == null)
			return false;
		String r = role.trim().toUpperCase();
		return r.equals("C") || r.equals("CHECKER") || r.equals("ADM-C") || r.equals("USR-C") || r.equals("USER-AUDIT");
	}

	@RequestMapping(value = "/FNCupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute FORMAT_NEW_CPR_Summary_Entity request, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userid != null ? userProfileRep.getUserRole(userid) : null;

			// Checkers verify; they must not submit modifications
			if (isCheckerOnly(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Checker cannot modify FORMAT_NEW_CPR. Current role: " + role);
			}
			if (asondate == null) {
				return ResponseEntity.badRequest().body("asondate is required.");
			}

			request.setReport_date(asondate);
			boolean submitted = BRRS_FORMAT_NEW_CPR_ReportService.updateReport(request);

			if (!submitted) {
				return ResponseEntity.ok("No changes were made.");
			}
			return ResponseEntity.ok("Modification saved. Pending Checker verification.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_EXPOSURES_ReportService BRRS_EXPOSURES_ReportService;

	@RequestMapping(value = "/Exposures_updateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute EXPOSURES_Summary_Entity request) {
		try {
			System.out.println("came to single controller");

			// ✅ set the asondate into entity
			request.setReport_date(asondate);
			// call services
			BRRS_EXPOSURES_ReportService.updateReport(request);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_FSI_ReportService BRRS_FSI_ReportService;

	@RequestMapping(value = "/FSIupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReport(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute FSI_Summary_Entity request) {
		try {
			System.out.println("came to single controller");

			// set the asondate into entity
			request.setREPORT_DATE(asondate);

			// call services
			boolean submitted = BRRS_FSI_ReportService.updateReport(request);

			if (!submitted) {
				return ResponseEntity.ok("No changes were made.");
			}
			return ResponseEntity.ok("Modification saved. Pending Checker verification.");
		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@Autowired
	private BorrowingFileUploadService service;

	@PostMapping("/uploadPlacementBorrowing")
	@ResponseBody
	public ResponseEntity<String> uploadPlacementBorrowing(@RequestParam("file") MultipartFile file,
			@RequestParam("asondate") String asondate, @RequestParam("category") String category) {

		logger.info("Received request to upload file: {} for date: {} and category: {}", file.getOriginalFilename(),
				asondate, category);

		try {
			String resultMessage = service.uploadBorrowingFile(file, asondate, category);
			return ResponseEntity.ok(resultMessage);
		} catch (IllegalArgumentException e) {
			logger.error("Validation error during file upload: {}", e.getMessage());
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
		} catch (Exception e) {
			logger.error("Server error processing file upload", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Upload failed due to server error: " + e.getMessage());
		}
	}

	@Autowired
	private SlsHistoricalDataUploadService slsHistoricalService;

	@PostMapping("/uploadSlsHistorical")
	@ResponseBody
	public ResponseEntity<String> uploadSlsHistorical(@RequestParam("file") MultipartFile file) {

		logger.info("Received request to upload SLS historical file: {}", file.getOriginalFilename());

		try {
			String resultMessage = slsHistoricalService.uploadSlsHistoricalFile(file);
			return ResponseEntity.ok(resultMessage);
		} catch (IllegalArgumentException e) {
			logger.error("Validation error during SLS file upload: {}", e.getMessage());
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
		} catch (Exception e) {
			logger.error("Server error processing SLS file upload", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Upload failed due to server error: " + e.getMessage());
		}
	}

	@Autowired
	BRRS_DBS10_FINCON_III_1C_ReportService BRRS_DBS10_FINCON_III_1C_ReportService;

	@PostMapping("/DBS10_FINCON_III_1CupdateAll")
	public ResponseEntity<String> updateReportbg(
			@RequestParam("asondate") @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam("type") String type, HttpServletRequest request) {

		try {

			System.out.println("Came to single controller. Type : " + type + " Date : " + asondate);

			// Checkers verify; they must not submit modifications
			String userid = (String) request.getSession().getAttribute("USERID");
			String role = userid != null ? userProfileRep.getUserRole(userid) : null;
			if (isCheckerOnly(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Checker cannot modify DBS10_FINCON_III_1C. Current role: " + role);
			}

			boolean isResub = "RESUB".equalsIgnoreCase(type);

			Object entityInstance = isResub
					? new BRRS_DBS10_FINCON_III_1C_ReportService.DBS10_FINCON_III_1C_Manual_Archival_Summary_Entity()
					: new BRRS_DBS10_FINCON_III_1C_ReportService.DBS10_FINCON_III_1C_Manual_Summary_Entity();

			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);

			binder.bind(request);

			// Set report date
			Method setDateMethod = entityInstance.getClass().getMethod("setReport_date", Date.class);

			setDateMethod.invoke(entityInstance, asondate);

			System.out.println("Entity Created : " + entityInstance.getClass().getSimpleName());

			boolean submitted = BRRS_DBS10_FINCON_III_1C_ReportService.updateReport(entityInstance, type);

			// Resubmission is not part of the Maker-Checker flow (unchanged behaviour)
			if (isResub) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}
			if (!submitted) {
				return ResponseEntity.ok("No changes were made.");
			}
			return ResponseEntity.ok("Modification saved. Pending Checker verification.");

		} catch (Exception e) {

			e.printStackTrace();

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed : " + root.getMessage());
		}
	}

	// =====================================================
	// UFCE_CALCULATION
	// =====================================================

	@Autowired
	BRRS_UFCE_CALCULATION_ReportService BRRS_UFCE_CALCULATION_ReportService;

	// =====================================================
	// UFCE_CALCULATION - UPDATE
	// =====================================================

	@PostMapping("/UFCE_CALCULATIONupdateAll")
	@ResponseBody
	public ResponseEntity<String> updateUFCECalculation(@RequestParam("asondate") String asondateStr,
			@RequestParam("type") String type, @RequestParam("screen") String screen, HttpServletRequest request) {

		try {
			logger.info("Came to UFCE_CALCULATION Update Controller");
			Date asondate = BRRS_UFCE_CALCULATION_ReportService.parseFlexibleDate(asondateStr);
			if (asondate == null) {
				logger.warn("Could not parse asondate '{}' for UFCE_CALCULATION update", asondateStr);
				return ResponseEntity.status(HttpStatus.BAD_REQUEST)
						.body("Update Failed: Invalid or missing report date: " + asondateStr);
			}

			logger.info("Type: {} | Screen: {} | Date: {}", type, screen, asondate);

			// MAKER-CHECKER: NORMAL summary edits are staged in the MOD table for Checker
			// approval, so only Makers may submit them (server-side gate).
			boolean isNormalSummary = !"RESUB".equalsIgnoreCase(type) && "summary".equalsIgnoreCase(screen);
			if (isNormalSummary) {
				String userid = (String) request.getSession().getAttribute("USERID");
				String role = userid != null ? userProfileRep.getUserRole(userid) : null;
				if (!isMaker(role)) {
					return ResponseEntity.status(HttpStatus.FORBIDDEN)
							.body("Only Maker (or MAN/ADMIN) can submit UFCE_CALCULATION modifications. Current role: "
									+ role);
				}
			}

			Object entityInstance;

			if ("RESUB".equalsIgnoreCase(type)) {
				entityInstance = "summary".equalsIgnoreCase(screen)
						? new BRRS_UFCE_CALCULATION_ReportService.BRRS_UFCE_CALCULATION_ARCHIVAL_SUMMARYTABLE_MANUAL_ENTITY()
						: new BRRS_UFCE_CALCULATION_ReportService.BRRS_UFCE_CALCULATION_SUMMARY_ARCHIVALTABLE_ENTITY();
			} else {
				entityInstance = "summary".equalsIgnoreCase(screen)
						? new BRRS_UFCE_CALCULATION_ReportService.BRRS_UFCE_CALCULATION_SUMMARYTABLE_MANUAL_ENTITY()
						: new BRRS_UFCE_CALCULATION_ReportService.BRRS_UFCE_CALCULATION_DETAILTABLE_ENTITY();
			}

			// Bind with per-field type coercion so "NIL" / "1,234.56" / "" don't blow up
			// BigDecimal fields
			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);
			binder.registerCustomEditor(BigDecimal.class, new java.beans.PropertyEditorSupport() {
				@Override
				public void setAsText(String text) {
					if (text == null) {
						setValue(null);
						return;
					}
					String t = text.trim().replace(",", "");
					if (t.isEmpty() || "nil".equalsIgnoreCase(t) || "null".equalsIgnoreCase(t) || "-".equals(t)
							|| "N/A".equalsIgnoreCase(t)) {
						setValue(null);
						return;
					}
					try {
						setValue(new BigDecimal(t));
					} catch (NumberFormatException nfe) {
						logger.warn("Unable to parse BigDecimal from '{}' — setting null", text);
						setValue(null);
					}
				}
			});
			binder.bind(request);

			Method setDateMethod = entityInstance.getClass().getMethod("setReport_date", Date.class);
			setDateMethod.invoke(entityInstance, asondate);

			logger.info("Entity Created: {}", entityInstance.getClass().getSimpleName());

			BRRS_UFCE_CALCULATION_ReportService.updateUFCEReport(entityInstance, type);

			if (isNormalSummary) {
				return ResponseEntity.ok("Submitted successfully. Any changes have been sent for Checker approval.");
			}
			if ("RESUB".equalsIgnoreCase(type)) {
				return ResponseEntity.ok("Resubmission Updated Successfully");
			}
			return ResponseEntity.ok("UFCE_CALCULATION Modified Successfully.");

		} catch (SecurityException se) {
			logger.warn("UFCE_CALCULATION update blocked: {}", se.getMessage());
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(se.getMessage());
		} catch (Exception e) {
			logger.error("Error in UFCE_CALCULATION update", e);

			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + root.getMessage());
		}
	}

	// =====================================================
	// UFCE_CALCULATION - CHECKER (verify by audit id)
	// Audit screen "Verify" button -> promotes MOD -> LIVE
	// =====================================================

	@RequestMapping(value = "/verifyAuditUFCE", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> verifyAuditUFCE(@RequestParam("auditId") Long auditId, HttpServletRequest req) {
		try {
			String userid = (String) req.getSession().getAttribute("USERID");
			String role = userProfileRep.getUserRole(userid);

			if (!isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Checker (or MAN/ADMIN) can verify UFCE_CALCULATION. Current role: " + role);
			}

			logger.info("Came to verifyAuditUFCE (CHECKER) for auditId={}, role={}", auditId, role);

			auditService.verifyAndTransferReport(auditId);

			return ResponseEntity.ok("Verified and transferred successfully.");
		} catch (SecurityException se) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(se.getMessage());
		} catch (Exception e) {
			logger.error("Error in verifyAuditUFCE", e);
			Throwable root = e;
			while (root.getCause() != null) {
				root = root.getCause();
			}
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Verify Failed: " + root.getMessage());
		}
	}

	// =====================================================
	// UFCE_CALCULATION - RESUBMISSION
	// =====================================================

	@RequestMapping(value = "/UpdateUFCE_CALCULATION_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateUFCECalculationReSub(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@RequestParam("screen") String screen, HttpServletRequest req) {

		try {
			logger.info("Came to UFCE_CALCULATION Resub Controller");
			logger.info("Screen: {}", screen);

			Object entityInstance;
			if ("summary".equalsIgnoreCase(screen)) {
				entityInstance = new BRRS_UFCE_CALCULATION_ReportService.BRRS_UFCE_CALCULATION_ARCHIVAL_SUMMARYTABLE_MANUAL_ENTITY();
			} else {
				entityInstance = new BRRS_UFCE_CALCULATION_ReportService.BRRS_UFCE_CALCULATION_ARCHIVAL_SUMMARYTABLE_MANUAL_ENTITY();
			}

			ServletRequestDataBinder binder = new ServletRequestDataBinder(entityInstance);
			binder.registerCustomEditor(BigDecimal.class, new java.beans.PropertyEditorSupport() {
				@Override
				public void setAsText(String text) {
					if (text == null) {
						setValue(null);
						return;
					}
					String t = text.trim().replace(",", "");
					if (t.isEmpty() || "nil".equalsIgnoreCase(t) || "null".equalsIgnoreCase(t) || "-".equals(t)
							|| "N/A".equalsIgnoreCase(t)) {
						setValue(null);
						return;
					}
					try {
						setValue(new BigDecimal(t));
					} catch (NumberFormatException nfe) {
						logger.warn("Unable to parse BigDecimal from '{}' — setting null", text);
						setValue(null);
					}
				}
			});
			binder.bind(req);

			Method setDateMethod = entityInstance.getClass().getMethod("setReport_date", Date.class);
			if (asondate != null) {
				setDateMethod.invoke(entityInstance, asondate);
			}

			logger.info("Entity: {}", entityInstance.getClass().getSimpleName());

			BRRS_UFCE_CALCULATION_ReportService.updateUFCEReport(entityInstance, "RESUB");

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {
			logger.error("Error in UFCE_CALCULATION resubmission", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}

	// =====================================================
	// UFCE_CALCULATION - NAVIGATE TO DETAIL
	// =====================================================

	@RequestMapping(value = "/UFCE_CALCULATION/detail", method = RequestMethod.GET)
	public ModelAndView navigateToUFCEDetail(@RequestParam("reportId") String reportId,
			@RequestParam("fromdate") String fromdate, @RequestParam("todate") String todate,
			@RequestParam("currency") String currency, @RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version, HttpServletRequest req, Model md) {

		// Convert version String to BigDecimal
		BigDecimal versionDecimal = null;
		if (version != null && !version.trim().isEmpty() && !"null".equalsIgnoreCase(version)
				&& !"undefined".equalsIgnoreCase(version)) {
			try {
				versionDecimal = new BigDecimal(version);
			} catch (NumberFormatException e) {
				versionDecimal = null;
			}
		}

		return BRRS_UFCE_CALCULATION_ReportService.getUFCEView(reportId, fromdate, todate, currency, "detail", null,
				type, versionDecimal, req, md);
	}

	// =====================================================
	// UFCE_CALCULATION - MODIFY VIEW
	// =====================================================

	@RequestMapping(value = "/UFCE_CALCULATION/modify", method = RequestMethod.GET)
	public ModelAndView navigateToUFCEModify(@RequestParam("reportId") String reportId,
			@RequestParam("fromdate") String fromdate, @RequestParam("todate") String todate,
			@RequestParam("currency") String currency, @RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version, HttpServletRequest req, Model md) {

		// Convert version String to BigDecimal
		BigDecimal versionDecimal = null;
		if (version != null && !version.trim().isEmpty() && !"null".equalsIgnoreCase(version)
				&& !"undefined".equalsIgnoreCase(version)) {
			try {
				versionDecimal = new BigDecimal(version);
			} catch (NumberFormatException e) {
				versionDecimal = null;
			}
		}

		return BRRS_UFCE_CALCULATION_ReportService.getUFCEModifyView(reportId, fromdate, todate, currency, "summary",
				null, type, versionDecimal, req, md);
	}

	// =====================================================
	// UFCE_CALCULATION - ARCHIVAL & RESUB LISTS
	// =====================================================

	@GetMapping("/UFCE_CALCULATION/archivalList")
	@ResponseBody
	public List<Object[]> getUFCECalculationArchivalList() {
		logger.info("Fetching UFCE_CALCULATION archival list");
		try {
			List<Object[]> combinedList = new ArrayList<>();
			combinedList.addAll(BRRS_UFCE_CALCULATION_ReportService.getCalculationArchivalSummaryList());
			combinedList.addAll(BRRS_UFCE_CALCULATION_ReportService.getManualEntryArchivalSummaryList());
			return combinedList;
		} catch (Exception e) {
			logger.error("Error fetching UFCE_CALCULATION archival list", e);
			return Collections.emptyList();
		}
	}

	@GetMapping("/UFCE_CALCULATION/resubList")
	@ResponseBody
	public List<Object[]> getUFCECalculationResubList() {
		logger.info("Fetching UFCE_CALCULATION resub list");
		try {
			List<Object[]> combinedList = new ArrayList<>();
			combinedList.addAll(BRRS_UFCE_CALCULATION_ReportService.getResubCalculationSummaryDataAsArray(null, null));
			combinedList.addAll(BRRS_UFCE_CALCULATION_ReportService.getResubManualEntrySummaryDataAsArray(null, null));
			return combinedList;
		} catch (Exception e) {
			logger.error("Error fetching UFCE_CALCULATION resub list", e);
			return Collections.emptyList();
		}
	}

	@GetMapping("/UFCE_CALCULATION/manualArchivalList")
	@ResponseBody
	public List<Object[]> getUFCECalculationManualArchivalList() {
		logger.info("Fetching UFCE_CALCULATION manual archival list");
		try {
			return BRRS_UFCE_CALCULATION_ReportService.getManualEntryArchivalSummaryList();
		} catch (Exception e) {
			logger.error("Error fetching UFCE_CALCULATION manual archival list", e);
			return Collections.emptyList();
		}
	}

	// =====================================================
	// UFCE_CALCULATION - GET LATEST VERSIONS
	// =====================================================

	@GetMapping("/UFCE_CALCULATION/latestVersions")
	@ResponseBody
	public Map<String, Object> getUFCECalculationLatestVersions(@RequestParam("todate") String todate) {
		Map<String, Object> response = new HashMap<>();

		logger.info("UFCE_CALCULATION latestVersions — todate={}", todate);

		try {
			if (todate == null || todate.trim().isEmpty()) {
				response.put("calculation", BigDecimal.ZERO);
				response.put("manual", BigDecimal.ZERO);
				response.put("success", false);
				response.put("error", "todate is required");
				return response;
			}

			Date reportDate = null;
			String raw = todate.trim();

			// Fallback 1: dd-MMM-yyyy (the canonical format used by the report)
			try {
				reportDate = dateFormat.parse(raw);
			} catch (ParseException e1) {
				// Fallback 2: dd/MM/yyyy (browser-native)
				try {
					reportDate = new SimpleDateFormat("dd/MM/yyyy").parse(raw);
				} catch (ParseException e2) {
					// Fallback 3: dd-MM-yyyy
					try {
						reportDate = new SimpleDateFormat("dd-MM-yyyy").parse(raw);
					} catch (ParseException e3) {
						logger.warn("UFCE_CALCULATION latestVersions — unable to parse '{}' with any supported format",
								raw);
						response.put("calculation", BigDecimal.ZERO);
						response.put("manual", BigDecimal.ZERO);
						response.put("success", false);
						response.put("error", "Unparseable todate: " + raw);
						return response;
					}
				}
			}

			logger.info("UFCE_CALCULATION latestVersions — parsed todate={} as {}", raw, dateFormat.format(reportDate));

			BigDecimal calcVersion = BRRS_UFCE_CALCULATION_ReportService.getLatestCalculationVersion(reportDate);
			BigDecimal manualVersion = BRRS_UFCE_CALCULATION_ReportService.getLatestManualEntryVersion(reportDate);

			response.put("calculation", calcVersion != null ? calcVersion : BigDecimal.ZERO);
			response.put("manual", manualVersion != null ? manualVersion : BigDecimal.ZERO);
			response.put("success", true);

			logger.info("UFCE_CALCULATION latestVersions — calc={} manual={}", response.get("calculation"),
					response.get("manual"));

		} catch (Exception e) {
			logger.error("Error fetching latest versions", e);
			response.put("calculation", BigDecimal.ZERO);
			response.put("manual", BigDecimal.ZERO);
			response.put("success", false);
			response.put("error", e.getMessage());
		}

		return response;
	}

	// =====================================================
	// UFCE_CALCULATION - REGENERATE (calls PL/SQL procedure)
	// =====================================================

	@PostMapping("/UFCE_CALCULATION/regenprocedure")
	@ResponseBody
	public ResponseEntity<String> regenUFCECalculation(@RequestParam("reportid") String reportid,
			@RequestParam("asondate") String asondate,
			@RequestParam(value = "todate", required = false) String todate, HttpServletRequest request) {

		logger.info("UFCE_CALCULATION regenprocedure called — reportid={} asondate={} todate={}", reportid, asondate,
				todate);

		try {
			// Regenerate overwrites the calculated block (R6-R8, R27-R33), so it is limited to
			// Maker / Checker style roles (same role helpers as Modify / Verify).
			String userid = (String) request.getSession().getAttribute("USERID");
			String role = userid != null ? userProfileRep.getUserRole(userid) : null;
			if (!isMaker(role) && !isChecker(role)) {
				return ResponseEntity.status(HttpStatus.FORBIDDEN)
						.body("Only Maker/Checker (or MAN/ADMIN) can regenerate UFCE_CALCULATION. Current role: "
								+ role);
			}

			// Never call the procedure with a date we could not understand.
			Date d = BRRS_UFCE_CALCULATION_ReportService.parseFlexibleDate(asondate);
			if (d == null) {
				return ResponseEntity.status(HttpStatus.BAD_REQUEST)
						.body("Regeneration failed: invalid or missing report date: " + asondate);
			}
			// The procedure expects dd-MM-yyyy (same as BRRS_Q_FAS / MDISB1 procedures)
			String procDate = new SimpleDateFormat("dd-MM-yyyy").format(d);

			// Call the PL/SQL procedure
			jdbcTemplate.update("BEGIN BRRS_UFCE_CALCULATION_SUMMARY_PROCEDURE(?); END;", procDate);
			logger.info("UFCE_CALCULATION regenprocedure completed for {}", procDate);

			// Confirm the procedure really produced the calculation row the screen reads.
			List<?> produced = BRRS_UFCE_CALCULATION_ReportService.getCalculationSummaryDataByDate(d);

			try {
				auditService.createBusinessAudit(userid, "REGENERATE", "UFCE Calculation Summary Screen", null,
						"BRRS_UFCE_CALCULATION_SUMMARYTABLE");
			} catch (Exception ae) {
				logger.warn("UFCE_CALCULATION regenerate audit failed (non-fatal): {}", ae.getMessage());
			}

			if (produced == null || produced.isEmpty()) {
				return ResponseEntity.ok("Regeneration ran, but no calculation row exists for " + procDate
						+ ". Please check the source data for this date.");
			}
			return ResponseEntity.ok("Regeneration completed successfully.");

		} catch (Exception e) {
			logger.error("UFCE_CALCULATION regenprocedure failed", e);
			Throwable root = e;
			while (root.getCause() != null)
				root = root.getCause();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Regeneration failed: " + root.getMessage());
		}
	}

	// =====================================================
	// UFCE_CALCULATION - DOWNLOAD PDF
	// =====================================================

	@GetMapping("/UFCE_CALCULATION/downloadPdf")
	public void downloadUFCECalculationPdf(@RequestParam("reportId") String reportId,
			@RequestParam("fromdate") String fromdate, @RequestParam("todate") String todate,
			@RequestParam("currency") String currency, @RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "filename", required = false) String filename,
			@RequestParam(value = "dtltype", required = false) String dtltype, HttpServletResponse response) {

		try {
			// Normalise dates → dd-MMM-yyyy
			fromdate = tryFormat(fromdate);
			todate = tryFormat(todate);

			BigDecimal versionDecimal = null;
			if (version != null && !version.trim().isEmpty() && !"null".equalsIgnoreCase(version)
					&& !"undefined".equalsIgnoreCase(version)) {
				try {
					versionDecimal = new BigDecimal(version);
				} catch (NumberFormatException nfe) {
					versionDecimal = null;
				}
			}

			String defaultFilename = (filename != null && !filename.trim().isEmpty()) ? filename
					: "UFCE_CALCULATION.xlsx";

			logger.info(
					"UFCE_CALCULATION downloadPdf — reportId={} filename={} fromdate={} todate={} type={} version={}",
					reportId, defaultFilename, fromdate, todate, type, versionDecimal);

			// Built directly by the UFCE service (a real PDF). The central
			// regreportServices.getPdfDownloadFile() did not produce a PDF for UFCE_CALCULATION,
			// which ended in "No PDF data generated" / HTTP 204 (nothing downloaded).
			byte[] pdfBytes = BRRS_UFCE_CALCULATION_ReportService.getUFCEUploadablePDF(defaultFilename, reportId,
					fromdate, todate, currency, dtltype, type, versionDecimal, null);

			if (pdfBytes == null || pdfBytes.length == 0) {
				logger.warn("UFCE_CALCULATION: No PDF data generated");
				response.setStatus(HttpServletResponse.SC_NO_CONTENT);
				return;
			}

			response.setContentType("application/pdf");
			response.setHeader("Content-Disposition", "attachment; filename=\"UFCE_CALCULATION.pdf\"");
			response.setContentLength(pdfBytes.length);

			try (ServletOutputStream out = response.getOutputStream()) {
				out.write(pdfBytes);
				out.flush();
			}

			logger.info("UFCE_CALCULATION PDF downloaded successfully ({} bytes)", pdfBytes.length);

		} catch (Exception e) {
			logger.error("UFCE_CALCULATION PDF download failed", e);
			response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
		}
	}

	private String tryFormat(String dateStr) {
		if (dateStr == null || dateStr.trim().isEmpty())
			return dateStr;
		try {
			return dateFormat.format(new SimpleDateFormat("dd/MM/yyyy").parse(dateStr.trim()));
		} catch (Exception e1) {
			try {
				return dateFormat.format(new SimpleDateFormat("dd-MMM-yyyy").parse(dateStr.trim()));
			} catch (Exception e2) {
				try {
					return dateFormat.format(new SimpleDateFormat("dd-MM-yyyy").parse(dateStr.trim()));
				} catch (Exception e3) {
					logger.warn("tryFormat: unable to parse '{}', returning as-is", dateStr);
					return dateStr;
				}
			}
		}
	}

	// =====================================================
	// UFCE_CALCULATION - DOWNLOAD EXCEL
	// =====================================================

	@GetMapping("/UFCE_CALCULATION/downloadExcel")
	@ResponseBody
	public ResponseEntity<ByteArrayResource> downloadUFCECalculationExcel(@RequestParam("reportId") String reportId,
			@RequestParam("fromdate") String fromdate, @RequestParam("todate") String todate,
			@RequestParam("currency") String currency, @RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version,
			@RequestParam(value = "dtltype", required = false) String dtltype,
			@RequestParam(value = "filename", required = false) String filename) {

		try {
			fromdate = tryFormat(fromdate);
			todate = tryFormat(todate);

			BigDecimal versionDecimal = null;
			if (version != null && !version.trim().isEmpty() && !"null".equalsIgnoreCase(version)
					&& !"undefined".equalsIgnoreCase(version)) {
				try {
					versionDecimal = new BigDecimal(version);
				} catch (NumberFormatException nfe) {
					versionDecimal = null;
				}
			}

			String defaultFilename = (filename != null && !filename.trim().isEmpty()) ? filename
					: "UFCE_CALCULATION.xlsx";

			logger.info(
					"UFCE_CALCULATION downloadExcel — reportId={} filename={} fromdate={} todate={} type={} version={}",
					reportId, defaultFilename, fromdate, todate, type, versionDecimal);

			byte[] excelData = BRRS_UFCE_CALCULATION_ReportService.getUFCEUploadableExcel(defaultFilename, reportId,
					fromdate, todate, currency, dtltype, type, versionDecimal, null);

			if (excelData == null || excelData.length == 0) {
				logger.warn("UFCE_CALCULATION: No Excel data generated");
				return ResponseEntity.noContent().build();
			}

			ByteArrayResource resource = new ByteArrayResource(excelData);
			HttpHeaders headers = new HttpHeaders();
			String finalFilename = defaultFilename.endsWith(".xlsx") ? defaultFilename : defaultFilename + ".xlsx";
			headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + finalFilename);

			logger.info("UFCE_CALCULATION Excel downloaded successfully ({} bytes)", excelData.length);
			return ResponseEntity.ok().headers(headers).contentLength(excelData.length)
					.contentType(MediaType
							.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
					.body(resource);

		} catch (Exception e) {
			logger.error("UFCE_CALCULATION Excel download failed", e);
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
		}
	}

	// =====================================================
	// UFCE_CALCULATION - QUICK VIEW
	// =====================================================

	@RequestMapping(value = "/UFCE_CALCULATION/view", method = RequestMethod.GET)
	public ModelAndView getUFCECalculationView(@RequestParam("reportId") String reportId,
			@RequestParam("fromdate") String fromdate, @RequestParam("todate") String todate,
			@RequestParam("currency") String currency,
			@RequestParam(value = "dtltype", required = false) String dtltype,
			@RequestParam(value = "type", required = false) String type,
			@RequestParam(value = "version", required = false) String version, HttpServletRequest req, Model md) {

		// Convert version String to BigDecimal
		BigDecimal versionDecimal = null;
		if (version != null && !version.trim().isEmpty() && !"null".equalsIgnoreCase(version)
				&& !"undefined".equalsIgnoreCase(version)) {
			try {
				versionDecimal = new BigDecimal(version);
			} catch (NumberFormatException e) {
				versionDecimal = null;
			}
		}

		String viewType = (dtltype != null && "detail".equalsIgnoreCase(dtltype)) ? "detail" : "summary";

		return BRRS_UFCE_CALCULATION_ReportService.getUFCEView(reportId, fromdate, todate, currency, viewType, null,
				type, versionDecimal, req, md);
	}

	@GetMapping("/downloadPULA_CFSConsolidatedExcel")
	public void downloadPULA_CFSConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadPULA_CFSFile(filename, asondate, fromdate, todate,
				currency, type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}

	@GetMapping("/downloadPILLER_3_DISCLOSUREConsolidatedExcel")
	public void downloadPILLER_3_DISCLOSUREConsolidatedExcel(@RequestParam(required = false) String asondate,
			@RequestParam(required = false) String fromdate, @RequestParam(required = false) String todate,
			@RequestParam(required = false) String currency, @RequestParam(required = false) String type,
			@RequestParam(value = "format", required = false) String format,
			@RequestParam(required = false) BigDecimal version, @RequestParam(required = false) String filename,
			@RequestParam(required = false) String dtltype, HttpServletResponse response)
			throws IOException, ParseException {
		System.out.println("SerdownloadConsolidatedExcelvice: Generating report ");
		byte[] file = regreportServices.getConsolidatedDownloadPILLER_3_DISCLOSUREFile(filename, asondate, fromdate,
				todate, currency, type, format, version, dtltype);
		System.out.println("filename..." + filename);

		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + ".xlsx\"");
		response.getOutputStream().write(file);
		response.getOutputStream().flush();
	}
	@Autowired
	BRRS_MASTER_ReportService MASTER_ReportService;

	@RequestMapping(value = "/MASTERupdateAll", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateAllReports(
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,
			@ModelAttribute MASTER_Summary_Entity request1) {

		try {
			System.out.println("Came to single controller");

			if (asondate != null) {
				request1.setReport_date(asondate);
			}

			MASTER_ReportService.updateReport(request1);

			return ResponseEntity.ok("Modified Successfully. Record sent for Checker Approval.");

		} catch (Exception e) {
			e.printStackTrace();
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update Failed: " + e.getMessage());
		}
	}

	@RequestMapping(value = "/UpdateMASTER_ReSub", method = { RequestMethod.GET, RequestMethod.POST })
	@ResponseBody
	public ResponseEntity<String> updateReportReSub(

			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date asondate,

			@ModelAttribute BRRS_MASTER_ReportService.MASTER_Resub_Summary_Entity request,

			HttpServletRequest req) {

		try {

			System.out.println("Came to Resub Controller");

			if (asondate != null) {

				request.setReport_date(asondate);
				System.out.println("Set Report Date: " + asondate);

			} else {

				System.out.println("Asondate parameter is null; using entity value: " + request.getReport_date());
			}

			MASTER_ReportService.updateResubReport(request);

			return ResponseEntity.ok("Resubmission Updated Successfully");

		} catch (Exception e) {

			e.printStackTrace();

			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
					.body("Resubmission Update Failed: " + e.getMessage());
		}
	}
}