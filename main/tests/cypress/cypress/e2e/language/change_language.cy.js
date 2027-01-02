describe(__filename, function () {
  it('Check elements on the language page', function () {
    cy.visitOpenRefine();
    cy.get('.main-layout-panel').contains('Select preferred language');
    cy.get('select#langDD').should('exist');
    cy.get('#set-lang-button').should('exist');
  });

  it('Sorts languages with the browser locale and language code as a tie-breaker', function () {
    const languages = [
      { code: 'zz', label: 'Zulu' },
      { code: 'bb', label: 'Alpha' },
      { code: 'fr', label: 'Français' },
      { code: 'aa', label: 'Alpha' },
      { code: 'ru', label: 'Русский' },
    ];
    cy.intercept('GET', '**/command/core/get-languages*', { languages });

    cy.visitOpenRefine();
    cy.navigateTo('Language settings');
    cy.get('#langDD option').should('have.length', languages.length);
    cy.window().then((window) => {
      const collator = new window.Intl.Collator(window.navigator.language);
      const expectedCodes = languages
        .slice()
        .sort((a, b) => collator.compare(a.label, b.label) || (a.code < b.code ? -1 : a.code > b.code ? 1 : 0))
        .map((language) => language.code);
      cy.get('#langDD option').then(($options) => {
        const actualCodes = [...$options].map((option) => option.value);
        expect(actualCodes).to.deep.equal(expectedCodes);
      });
    });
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
