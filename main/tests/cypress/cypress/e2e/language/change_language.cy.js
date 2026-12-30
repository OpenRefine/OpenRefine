describe(__filename, function () {
  it('Check elements on the language page', function () {
    cy.visitOpenRefine();
    cy.get('.main-layout-panel').contains('Select preferred language');
    cy.get('select#langDD').should('exist');
    cy.navigateTo('Language settings');
    cy.get('.select2-selection').click();
    cy.get('.select2-search__field').type('zh');
    cy.get('.select2-results__option').contains('简体中文').click();
    cy.get('select#langDD').should('have.value', 'zh');
    cy.get('.select2-selection').click();
    cy.get('.select2-search__field').type('no-such-language');
    cy.get('.select2-results__option').contains('简体中文').should('not.exist');
    cy.get('.select2-search__field').clear();
    cy.get('.select2-results__option').contains('English').should('exist');
    cy.get('#set-lang-button').should('exist');
  });

  // This test can't be implemented
  // It's changing the UI for all subsequent tests
  // If it fails, the interface will remains in German, making subsequent tests fails
  // it('Change the language', function () {
  // 	cy.visitOpenRefine();
  // 	cy.navigateTo('Language settings');
  // 	cy.get('#langDD').select('de');
  // 	cy.get('#set-lang-button').click();
  // 	cy.get('#slogan').contains('Ein leistungsstarkes Werkzeug für die Bearbeitung von ungeordneten Daten.');
  // });
});
