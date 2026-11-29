// Cliente -> Servidor: "ordene este pedaco do vetor".
public class PedidoDeOrdenacao extends Comunicado
{
	private byte[] pedaco;

	public PedidoDeOrdenacao (byte[] pedaco) throws Exception
	{
		if (pedaco==null)
			throw new Exception ("Pedaco ausente");

		this.pedaco = pedaco;
	}

	public byte[] getPedaco ()
	{
		return this.pedaco;
	}

	public String toString ()
	{
		return "Pedido de ordenacao de "+this.pedaco.length+" itens";
	}
}
