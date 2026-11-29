public class TratadoraDeComunicadoDeDesligamento extends Thread
{
    private Parceiro servidor;
    private String identificadorServidor;
    private volatile boolean ativa;

    public TratadoraDeComunicadoDeDesligamento(Parceiro servidor, String identificadorServidor) throws Exception
    {
        if (servidor == null)
        {
            throw new Exception("Servidor ausente na tratadora de desligamento.");
        }

        this.servidor = servidor;
        this.identificadorServidor = identificadorServidor;
        this.ativa = true;
    }

    public void encerrarMonitoramento()
    {
        this.ativa = false;
    }

    @Override
    public void run()
    {
        while (this.ativa)
        {
            try
            {
                if (this.servidor.espie() instanceof ComunicadoDeDesligamento)
                {
                    LogCliente.erro("O servidor " + this.identificadorServidor + " solicitou desligamento (DESATIVAR). Encerrando o cliente.");
                    System.exit(0);
                }

                Thread.sleep(50);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                break;
            }
            catch (Exception e)
            {
                if (this.ativa)
                {
                    // Se a conexão cair inesperadamente, a thread de operação reportará o erro específico.
                    break;
                }
            }
        }
    }
}