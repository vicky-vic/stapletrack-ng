package ng.stapletrack.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import ng.stapletrack.config.SecurityConfig;
import ng.stapletrack.service.ImportService;

/** Data import is admin-only; the public never sees or reaches it. */
@WebMvcTest({ UploadController.class, LoginController.class })
@Import(SecurityConfig.class)
@TestPropertySource(properties = { "stapletrack.admin.username=admin", "stapletrack.admin.password=test-pass" })
class AdminSecurityTests {

	private static final MockMultipartFile FILE = new MockMultipartFile("file", "prices.xlsx",
			"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[] { 1 });

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private ImportService importService;

	@Test
	void visitorIsSentToSignInInsteadOfTheImportPage() throws Exception {
		mvc.perform(get("/admin/upload"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("**/login"));
	}

	@Test
	void visitorCannotImportEvenWithAValidForm() throws Exception {
		mvc.perform(multipart("/admin/upload").file(FILE).with(csrf()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrlPattern("**/login"));
		verify(importService, never()).importFile(any());
	}

	@Test
	void oldPublicUploadUrlNoLongerExists() throws Exception {
		mvc.perform(get("/upload")).andExpect(status().isNotFound());
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void adminSeesTheImportPage() throws Exception {
		mvc.perform(get("/admin/upload"))
				.andExpect(status().isOk())
				.andExpect(view().name("upload"))
				.andExpect(content().string(containsString("Sign out")));
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void importWithoutCsrfTokenIsRejected() throws Exception {
		mvc.perform(multipart("/admin/upload").file(FILE)).andExpect(status().isForbidden());
		verify(importService, never()).importFile(any());
	}

	@Test
	void navbarHidesAdminLinksFromVisitors() throws Exception {
		mvc.perform(get("/login"))
				.andExpect(status().isOk())
				.andExpect(content().string(not(containsString("/admin/upload"))))
				.andExpect(content().string(not(containsString("Sign out"))));
	}

	@Test
	void correctPasswordSignsInAndOpensTheImportPage() throws Exception {
		mvc.perform(formLogin("/login").user("admin").password("test-pass"))
				.andExpect(authenticated().withRoles("ADMIN"))
				.andExpect(redirectedUrl("/admin/upload"));
	}

	@Test
	void wrongPasswordIsRefused() throws Exception {
		mvc.perform(formLogin("/login").user("admin").password("guess"))
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?error"));
	}

}
